#!/usr/bin/env python3
"""Recognize license plates from a live camera feed with fast-alpr + OpenCV.

This is the live scanner used by the JavaFX "Scan plate" screen. It opens a
webcam (or a video file), runs plate detection + OCR on every frame, annotates
the feed, and reports stable reads on the console. The screen launches it with
``--json --once``, so progress stays on stderr and the first confirmed plate is
printed to stdout as one JSON object before the process exits.

A local virtual environment is created automatically next to this script
(``src/main/plate-recog-py/.venv``) on first run, and every later run re-uses
it. No manual activation or per-machine paths are needed. Copying the script
to another machine just triggers a fresh environment there; the venv is
ignored by git and does not need to be portable.

Usage:
    python src/main/plate-recog-py/live_plate_reader.py                # camera 0
    python src/main/plate-recog-py/live_plate_reader.py --camera 1     # other camera
    python src/main/plate-recog-py/live_plate_reader.py --headless     # console only
    python src/main/plate-recog-py/live_plate_reader.py --camera clip.mp4 --snapshot-dir out

For integrations, ``--json --once`` prints one JSON object per confirmed
plate on stdout and exits after the first read:
    python src/main/plate-recog-py/live_plate_reader.py --json --once

Environment overrides:
    LPR_BASE_PYTHON      Python 3.10+ interpreter used to build the venv
    LPR_SKIP_BOOTSTRAP=1 Use the current interpreter instead of the venv

The first run (with internet access) installs fast-alpr and OpenCV, which
takes a few minutes. The first recognition run downloads the ONNX models.

Keys (window must be focused):
    q / Esc  quit
    s        save the current annotated frame
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
from collections import defaultdict, deque
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
LOCAL_ENV_DIR = SCRIPT_DIR / ".venv"
REQUIREMENTS_FILE = SCRIPT_DIR / "requirements.txt"
FALLBACK_PACKAGES = ("fast-alpr[onnx]>=0.4,<1", "opencv-python>=4.9")
MIN_PYTHON = (3, 10)
PREFERRED_MAX_PYTHON = (3, 13)
PREFERRED_PYTHONS = ("3.12", "3.11", "3.10", "3.13")


# ---------------------------------------------------------------------------
# Local environment bootstrap
# ---------------------------------------------------------------------------


def _env_python(env_dir: Path) -> Path:
    if os.name == "nt":
        return env_dir / "Scripts" / "python.exe"
    return env_dir / "bin" / "python"


def _python_version(command: list[str]) -> tuple[int, int] | None:
    try:
        completed = subprocess.run(
            [
                *command,
                "-c",
                "import sys; print(f'{sys.version_info[0]}.{sys.version_info[1]}')",
            ],
            capture_output=True,
            text=True,
            timeout=30,
        )
    except (OSError, subprocess.SubprocessError):
        return None
    if completed.returncode != 0:
        return None
    try:
        major, minor = completed.stdout.strip().split(".", 1)
        return int(major), int(minor)
    except ValueError:
        return None


def _base_python_candidates() -> list[tuple[list[str], tuple[int, int]]]:
    override = os.environ.get("LPR_BASE_PYTHON")
    if override:
        version = _python_version([override])
        if version is None or version < MIN_PYTHON:
            raise SystemExit(
                f"LPR_BASE_PYTHON={override!r} is not a usable Python "
                f"{MIN_PYTHON[0]}.{MIN_PYTHON[1]}+ interpreter."
            )
        return [([override], version)]

    current = [sys.executable]
    current_version = sys.version_info[:2]
    candidates: list[list[str]] = []

    # Prefer the interpreter that launched us when it is a known-good version.
    if MIN_PYTHON <= current_version <= PREFERRED_MAX_PYTHON:
        candidates.append(current)

    for version_name in PREFERRED_PYTHONS:
        found = shutil.which(f"python{version_name}")
        if found:
            candidates.append([found])

    if os.name == "nt":
        launcher = shutil.which("py")
        if launcher:
            candidates.extend(
                [[launcher, f"-{version_name}"] for version_name in PREFERRED_PYTHONS]
            )

    # Newer interpreters are still worth trying if ONNX Runtime has wheels.
    if current_version >= MIN_PYTHON:
        candidates.append(current)

    usable: list[tuple[list[str], tuple[int, int]]] = []
    seen: set[str] = set()
    for command in candidates:
        version = _python_version(command)
        if version is None or version < MIN_PYTHON:
            continue
        key = " ".join(command)
        if key in seen:
            continue
        seen.add(key)
        usable.append((command, version))
    return usable


def _environment_ready(env_python: Path) -> bool:
    if not env_python.is_file():
        return False
    check = (
        "import sys\n"
        "if sys.version_info < (3, 10):\n"
        "    raise SystemExit(1)\n"
        "import cv2, fast_alpr\n"
    )
    try:
        completed = subprocess.run(
            [str(env_python), "-c", check],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            timeout=60,
        )
    except (OSError, subprocess.SubprocessError):
        return False
    return completed.returncode == 0


def _has_preview_support(env_python: Path) -> bool:
    check = "import cv2; raise SystemExit(0 if hasattr(cv2, 'imshow') else 1)"
    try:
        completed = subprocess.run(
            [str(env_python), "-c", check],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            timeout=60,
        )
    except (OSError, subprocess.SubprocessError):
        return False
    return completed.returncode == 0


def _run_checked(command: list[str], action: str) -> None:
    if subprocess.run(command, stdout=sys.stderr).returncode != 0:
        raise RuntimeError(f"could not {action}")


def _install_dependencies(env_python: Path) -> None:
    if REQUIREMENTS_FILE.is_file():
        package_args = ["-r", str(REQUIREMENTS_FILE)]
    else:
        package_args = list(FALLBACK_PACKAGES)

    print("Upgrading pip...", file=sys.stderr, flush=True)
    _run_checked(
        [str(env_python), "-m", "pip", "install", "--upgrade", "pip"],
        "upgrade pip",
    )

    print(
        "Installing fast-alpr + OpenCV (this can take a few minutes)...",
        file=sys.stderr,
        flush=True,
    )
    _run_checked(
        [str(env_python), "-m", "pip", "install", *package_args],
        "install dependencies",
    )

    # fast-alpr depends on opencv-python-headless; make sure the GUI build
    # wins so cv2.imshow() works for the live preview.
    if not _has_preview_support(env_python):
        print("Adding OpenCV preview support...", file=sys.stderr, flush=True)
        _run_checked(
            [
                str(env_python),
                "-m",
                "pip",
                "install",
                "--force-reinstall",
                "--no-deps",
                "opencv-python>=4.9",
            ],
            "install the OpenCV GUI build",
        )


def _bootstrap_environment(env_python: Path) -> None:
    if LOCAL_ENV_DIR.exists():
        print(
            f"Removing unusable environment at {LOCAL_ENV_DIR}...",
            file=sys.stderr,
            flush=True,
        )
        shutil.rmtree(LOCAL_ENV_DIR, ignore_errors=True)
    if LOCAL_ENV_DIR.exists():
        raise SystemExit(
            f"Could not remove {LOCAL_ENV_DIR}. Delete it manually and try again."
        )

    candidates = _base_python_candidates()
    if not candidates:
        raise SystemExit(
            "No Python 3.10+ interpreter found. Install Python 3.10-3.13 or set "
            "LPR_BASE_PYTHON to a compatible interpreter."
        )

    failures: list[str] = []
    for command, version in candidates:
        label = f"Python {version[0]}.{version[1]}"
        print(f"Creating local environment with {label}...", file=sys.stderr, flush=True)
        try:
            _run_checked(
                [*command, "-m", "venv", str(LOCAL_ENV_DIR)],
                "create the virtual environment",
            )
            _install_dependencies(env_python)
            if _environment_ready(env_python):
                print(
                    f"Local environment ready at {LOCAL_ENV_DIR}.",
                    file=sys.stderr,
                    flush=True,
                )
                return
            failures.append(f"{label}: dependencies could not be imported")
        except (OSError, RuntimeError) as exc:
            failures.append(f"{label}: {exc}")
        shutil.rmtree(LOCAL_ENV_DIR, ignore_errors=True)

    details = "\n  ".join(failures)
    raise SystemExit(
        "Could not create a working Python environment.\n"
        f"  {details}\n"
        "Install Python 3.10-3.13, or set LPR_BASE_PYTHON to a compatible "
        "interpreter, then rerun."
    )


def _running_from_env(env_python: Path) -> bool:
    current = os.path.normcase(os.path.abspath(sys.executable))
    target = os.path.normcase(os.path.abspath(env_python))
    return current == target


def _reexec_in_env(env_python: Path) -> None:
    command = [str(env_python), str(Path(sys.argv[0]).resolve()), *sys.argv[1:]]
    try:
        os.execv(str(env_python), command)
    except OSError:
        raise SystemExit(subprocess.call(command))


def ensure_local_environment() -> None:
    """Create/use the .venv beside this script, then restart inside it."""
    if os.environ.get("LPR_SKIP_BOOTSTRAP") == "1":
        return

    env_python = _env_python(LOCAL_ENV_DIR)

    if _running_from_env(env_python):
        if _environment_ready(env_python):
            return
        print("Local environment is incomplete; repairing...", file=sys.stderr, flush=True)
        try:
            _install_dependencies(env_python)
        except (OSError, RuntimeError) as exc:
            raise SystemExit(
                f"Could not repair {LOCAL_ENV_DIR}: {exc}\n"
                "Delete the folder and rerun this script."
            ) from exc
        if not _environment_ready(env_python):
            raise SystemExit(
                f"{LOCAL_ENV_DIR} is still not usable. Delete it and rerun."
            )
        return

    if _environment_ready(env_python):
        _reexec_in_env(env_python)
        return

    print(
        "No usable local Python environment found. Setting one up in "
        f"{LOCAL_ENV_DIR} (one-time setup)...",
        file=sys.stderr,
        flush=True,
    )
    _bootstrap_environment(env_python)
    _reexec_in_env(env_python)


if __name__ == "__main__":
    ensure_local_environment()

try:
    import cv2
    from fast_alpr import ALPR
except ImportError as exc:  # pragma: no cover - depends on the local env
    missing = getattr(exc, "name", None) or str(exc)
    raise SystemExit(
        f"Missing dependency: {missing}\n"
        "Rerun without LPR_SKIP_BOOTSTRAP=1 so the script can set up .venv."
    ) from exc

WINDOW_NAME = "fast-alpr live plate reader"
COLOR_VALID = (80, 220, 80)  # BGR green
COLOR_WEAK = (0, 165, 255)  # BGR amber
TEXT_COLOR = (15, 15, 15)

_NON_PLATE_CHARS = re.compile(r"[^A-Z0-9]")


@dataclass(frozen=True)
class PlateRead:
    """A single plate detection + OCR result for one frame."""

    text: str
    key: str  # normalized text, used for de-duplication
    confidence: float
    box: tuple[int, int, int, int]
    valid: bool


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Live license plate recognition with fast-alpr and OpenCV.",
    )
    parser.add_argument(
        "--camera",
        default="0",
        help="Camera index (e.g. 0) or path to a video file. Default: 0",
    )
    parser.add_argument("--width", type=int, default=1280, help="Requested capture width")
    parser.add_argument("--height", type=int, default=720, help="Requested capture height")
    parser.add_argument(
        "--min-confidence",
        type=float,
        default=0.50,
        help="Minimum mean OCR confidence (0-1) to accept a read. Default: 0.50",
    )
    parser.add_argument(
        "--min-length",
        type=int,
        default=3,
        help="Minimum number of letters/digits in a plate. Default: 3",
    )
    parser.add_argument(
        "--confirm-hits",
        type=int,
        default=2,
        help="Frames a plate must appear in before it is reported. Default: 2",
    )
    parser.add_argument(
        "--confirm-window",
        type=float,
        default=2.5,
        help="Time window (seconds) used for --confirm-hits. Default: 2.5",
    )
    parser.add_argument(
        "--cooldown",
        type=float,
        default=10.0,
        help="Seconds before the same plate is reported again. Default: 10",
    )
    parser.add_argument(
        "--detector-model",
        default="yolo-v9-t-384-license-plate-end2end",
        help="fast-alpr detector model name",
    )
    parser.add_argument(
        "--ocr-model",
        default="cct-xs-v2-global-model",
        help="fast-alpr OCR model name",
    )
    parser.add_argument(
        "--detector-confidence",
        type=float,
        default=0.40,
        help="Detector confidence threshold. Default: 0.40",
    )
    parser.add_argument(
        "--headless",
        action="store_true",
        help="Do not open a preview window (useful on servers / CI)",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="Print confirmed reads as JSON lines on stdout",
    )
    parser.add_argument(
        "--once",
        action="store_true",
        help="Exit after the first confirmed plate (useful for integrations)",
    )
    parser.add_argument(
        "--snapshot-dir",
        type=Path,
        help="If set, save an annotated image for every confirmed plate",
    )
    return parser.parse_args(argv)


def plate_key(text: str) -> str:
    """Normalize a plate string for de-duplication (e.g. 'AB-12 3' -> 'AB123')."""
    return _NON_PLATE_CHARS.sub("", text.upper())


def mean_confidence(value: float | list[float] | None) -> float:
    if value is None:
        return 0.0
    if isinstance(value, (list, tuple)):
        values = [float(v) for v in value]
        return sum(values) / len(values) if values else 0.0
    return float(value)


def detect_plates(
    alpr: ALPR,
    frame,
    min_confidence: float,
    min_length: int,
) -> list[PlateRead]:
    """Run detection + OCR once on a BGR frame."""
    reads: list[PlateRead] = []
    for result in alpr.predict(frame):
        ocr = result.ocr
        if ocr is None or not ocr.text:
            continue

        text = " ".join(str(ocr.text).upper().split())
        key = plate_key(text)
        if not key:
            continue

        confidence = mean_confidence(ocr.confidence)
        bbox = result.detection.bounding_box
        reads.append(
            PlateRead(
                text=text,
                key=key,
                confidence=confidence,
                box=(int(bbox.x1), int(bbox.y1), int(bbox.x2), int(bbox.y2)),
                valid=confidence >= min_confidence and len(key) >= min_length,
            )
        )
    return reads


def annotate(frame, reads: list[PlateRead], fps: float) -> None:
    """Draw boxes, labels and an FPS counter on the frame in place."""
    height, width = frame.shape[:2]
    font = cv2.FONT_HERSHEY_SIMPLEX

    for read in reads:
        x1, y1, x2, y2 = read.box
        x1 = max(0, min(x1, width - 1))
        y1 = max(0, min(y1, height - 1))
        x2 = max(x1 + 1, min(x2, width - 1))
        y2 = max(y1 + 1, min(y2, height - 1))

        color = COLOR_VALID if read.valid else COLOR_WEAK
        cv2.rectangle(frame, (x1, y1), (x2, y2), color, 2)

        label = f"{read.text}  {read.confidence:.0%}"
        label = "".join(ch if ch.isascii() else "?" for ch in label)
        scale = max(0.5, min(0.9, (x2 - x1) / 220.0))
        thickness = 2
        (text_width, text_height), baseline = cv2.getTextSize(
            label, font, scale, thickness
        )

        text_y = y1 - 8
        if text_y - text_height < 0:  # no room above the box; draw inside it
            text_y = y1 + text_height + 8

        cv2.rectangle(
            frame,
            (x1, text_y - text_height - 4),
            (x1 + text_width + 8, text_y + baseline),
            color,
            -1,
        )
        cv2.putText(
            frame,
            label,
            (x1 + 4, text_y),
            font,
            scale,
            TEXT_COLOR,
            thickness,
            cv2.LINE_AA,
        )

    fps_label = f"{fps:4.1f} FPS"
    cv2.putText(frame, fps_label, (12, 32), font, 0.7, (0, 0, 0), 4, cv2.LINE_AA)
    cv2.putText(frame, fps_label, (12, 32), font, 0.7, (255, 255, 255), 1, cv2.LINE_AA)
    cv2.putText(
        frame,
        "q: quit   s: snapshot",
        (12, height - 14),
        font,
        0.5,
        (0, 0, 0),
        3,
        cv2.LINE_AA,
    )
    cv2.putText(
        frame,
        "q: quit   s: snapshot",
        (12, height - 14),
        font,
        0.5,
        (255, 255, 255),
        1,
        cv2.LINE_AA,
    )


class PlateStabilizer:
    """Suppress flicker: report a plate after N hits, then rate-limit repeats."""

    def __init__(
        self,
        confirm_hits: int = 2,
        confirm_window: float = 2.5,
        cooldown: float = 10.0,
    ) -> None:
        self.confirm_hits = max(1, confirm_hits)
        self.confirm_window = max(0.1, confirm_window)
        self.cooldown = max(0.0, cooldown)
        self._hits: dict[str, deque[float]] = defaultdict(deque)
        self._last_reported: dict[str, float] = {}

    def observe(self, key: str, now: float) -> bool:
        """Record one sighting; return True when the plate should be reported."""
        hits = self._hits[key]
        hits.append(now)
        while hits and now - hits[0] > self.confirm_window:
            hits.popleft()

        if len(hits) < self.confirm_hits:
            return False

        last = self._last_reported.get(key)
        if last is not None and now - last < self.cooldown:
            return False

        self._last_reported[key] = now
        return True


def save_snapshot(
    directory: Path,
    frame,
    key: str,
    stamp: datetime,
) -> Path:
    directory.mkdir(parents=True, exist_ok=True)
    path = directory / f"{key}_{stamp:%Y%m%d_%H%M%S_%f}.jpg"
    if not cv2.imwrite(str(path), frame):
        print(f"Could not write snapshot to {path}", file=sys.stderr)
    return path


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    source: int | str = int(args.camera) if args.camera.isdigit() else args.camera
    is_video_file = isinstance(source, str) and Path(source).is_file()

    print(
        "Loading fast-alpr models (the first run downloads them)...",
        file=sys.stderr,
        flush=True,
    )
    try:
        alpr = ALPR(
            detector_model=args.detector_model,
            detector_conf_thresh=args.detector_confidence,
            ocr_model=args.ocr_model,
        )
    except Exception as exc:  # model download / ONNX runtime problems
        print(f"Failed to initialize fast-alpr: {exc}", file=sys.stderr)
        return 2

    capture = cv2.VideoCapture(source)
    if not capture.isOpened():
        print(f"Could not open video source {args.camera!r}.", file=sys.stderr)
        return 1

    if args.width > 0:
        capture.set(cv2.CAP_PROP_FRAME_WIDTH, args.width)
    if args.height > 0:
        capture.set(cv2.CAP_PROP_FRAME_HEIGHT, args.height)
    capture.set(cv2.CAP_PROP_BUFFERSIZE, 1)  # keep latency low when supported

    width = int(capture.get(cv2.CAP_PROP_FRAME_WIDTH))
    height = int(capture.get(cv2.CAP_PROP_FRAME_HEIGHT))
    print(
        f"Reading from {args.camera!r} at {width}x{height}.",
        file=sys.stderr,
        flush=True,
    )
    if args.headless:
        print("Headless mode - press Ctrl+C to stop.", file=sys.stderr, flush=True)
    else:
        print(
            "Preview open - press q or Esc in the window to stop.",
            file=sys.stderr,
            flush=True,
        )

    stabilizer = PlateStabilizer(
        confirm_hits=args.confirm_hits,
        confirm_window=args.confirm_window,
        cooldown=args.cooldown,
    )
    reported: set[str] = set()
    show_window = not args.headless
    fps = 0.0
    last_frame_time = time.perf_counter()
    consecutive_failures = 0
    frame_count = 0
    stop_after_read = False

    try:
        while True:
            ok, frame = capture.read()
            if not ok:
                if is_video_file:
                    break
                consecutive_failures += 1
                if consecutive_failures >= 30:
                    print("Camera stopped returning frames.", file=sys.stderr)
                    break
                time.sleep(0.02)
                continue
            consecutive_failures = 0
            frame_count += 1

            now = time.monotonic()
            reads = detect_plates(
                alpr,
                frame,
                min_confidence=args.min_confidence,
                min_length=args.min_length,
            )

            perf_now = time.perf_counter()
            delta = perf_now - last_frame_time
            last_frame_time = perf_now
            if delta > 0:
                instant_fps = 1.0 / delta
                fps = instant_fps if fps == 0.0 else fps * 0.9 + instant_fps * 0.1

            annotate(frame, reads, fps)

            reported_this_frame: set[str] = set()
            for read in reads:
                if not read.valid or read.key in reported_this_frame:
                    continue
                reported_this_frame.add(read.key)
                if not stabilizer.observe(read.key, now):
                    continue

                reported.add(read.key)
                stamp = datetime.now()
                if args.json:
                    print(
                        json.dumps(
                            {
                                "plate": read.key,
                                "text": read.text,
                                "confidence": round(read.confidence, 4),
                                "box": list(read.box),
                                "timestamp": stamp.isoformat(timespec="seconds"),
                            }
                        ),
                        flush=True,
                    )
                else:
                    print(
                        f"{stamp:%Y-%m-%d %H:%M:%S}  {read.text:<10} "
                        f"{read.confidence:6.1%}  box={read.box}",
                        flush=True,
                    )
                if args.snapshot_dir is not None:
                    saved = save_snapshot(args.snapshot_dir, frame, read.key, stamp)
                    print(f"  snapshot: {saved}", file=sys.stderr, flush=True)
                if args.once:
                    stop_after_read = True
                    break

            if stop_after_read:
                break

            if show_window:
                try:
                    cv2.imshow(WINDOW_NAME, frame)
                    pressed = cv2.waitKey(1) & 0xFF
                    if pressed in (ord("q"), 27):
                        break
                    if pressed == ord("s"):
                        saved = save_snapshot(
                            args.snapshot_dir or Path("snapshots"),
                            frame,
                            "manual",
                            datetime.now(),
                        )
                        print(f"Saved {saved}", file=sys.stderr, flush=True)
                    if cv2.getWindowProperty(WINDOW_NAME, cv2.WND_PROP_VISIBLE) < 1:
                        break
                except cv2.error as exc:
                    print(
                        f"Preview window unavailable ({exc}); continuing headless.",
                        file=sys.stderr,
                    )
                    show_window = False
                    try:
                        cv2.destroyAllWindows()
                    except cv2.error:
                        pass
    except KeyboardInterrupt:
        print(file=sys.stderr)
    finally:
        capture.release()
        if show_window:
            cv2.destroyAllWindows()

    print(
        f"Stopped after {frame_count} frame(s); "
        f"reported {len(reported)} unique plate(s).",
        file=sys.stderr,
        flush=True,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
