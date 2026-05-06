# 🔒 PrivacyGuard

**Real-time face monitoring for desktop privacy — runs 100 % locally, retains zero data.**

PrivacyGuard watches your environment through your webcam using OpenCV's Haar Cascade face detector.  The moment more than one face is visible, the application replaces the screen with a full black overlay, hiding any private content until you are alone again.  All processing happens on your machine; no image, frame, or detection result is ever written to disk or sent over a network.

---

## Features

| Feature | Detail |
|---|---|
| Real-time face detection | OpenCV Haar Cascade (`haarcascade_frontalface_default.xml`), ~15 fps |
| Automatic privacy screen | Black overlay with warning when ≥ 2 faces detected |
| In-memory session stats | Frame count, privacy activations, max faces — cleared on stop |
| Lightweight | ~5 % CPU on a modern laptop; no GPU required |
| Fully offline | No cloud, no telemetry, no network calls |
| Cross-platform | Linux · macOS · Windows (x64) |

---

## Requirements

| Tool | Version |
|---|---|
| Java JDK | 17 or newer |
| Apache Maven | 3.8 or newer |
| OpenCV | 4.9.0 Java bindings (JAR + native lib) |
| Webcam | Any V4L2 / DirectShow / AVFoundation device |

---

## Project Structure

```
PrivacyGuard/
├── pom.xml                              Maven build descriptor
├── lib/
│   ├── opencv.jar                       ← you place this here (see Setup)
│   └── native/
│       ├── libopencv_java490.so         ← Linux native lib
│       ├── libopencv_java490.dylib      ← macOS native lib
│       └── opencv_java490.dll           ← Windows DLL
├── scripts/
│   ├── setup.sh                         Linux / macOS automated setup
│   ├── setup.bat                        Windows setup guide
│   └── run.sh                           Launcher helper
└── src/main/java/com/privacyguard/
    ├── PrivacyGuardApp.java             Entry point
    ├── core/
    │   ├── CameraService.java           Webcam capture loop
    │   ├── FaceDetectionService.java    Haar cascade wrapper
    │   ├── FrameResult.java             Immutable frame+detection result
    │   └── SessionManager.java         In-memory session state
    ├── ui/
    │   ├── MainWindow.java             Primary Swing frame
    │   └── CameraPanel.java            Live feed / privacy overlay panel
    └── util/
        ├── OpenCVLoader.java           Native library bootstrap
        └── MatToBufferedImage.java     OpenCV Mat → BufferedImage converter
```

---

## Setup

### Option A — Automated (Linux / macOS)

```bash
chmod +x scripts/setup.sh
./scripts/setup.sh
```

The script will:
1. Install OpenCV via `apt` (Debian/Ubuntu) or `brew` (macOS).
2. Copy `opencv.jar` and the native library into `lib/`.
3. Copy the Haar cascade XML into `src/main/resources/haarcascades/`.
4. Run `mvn clean package`.

### Option B — Manual (all platforms)

#### 1. Get OpenCV 4.9.0

**Linux (Debian/Ubuntu)**
```bash
sudo apt-get install libopencv-java libopencv-dev
# Locate files:
find /usr/share/java -name 'opencv*.jar'     # → opencv.jar
find /usr/lib -name 'libopencv_java*.so'     # → native lib
```

**macOS**
```bash
brew install opencv
find /usr/local/Cellar /opt/homebrew -name 'opencv*.jar'
find /usr/local/lib    /opt/homebrew -name 'libopencv_java*.dylib'
```

**Windows**
Download the self-extracting archive from
https://sourceforge.net/projects/opencvlibrary/files/4.9.0/
and extract to `C:\opencv`.

#### 2. Place files

```
lib/
  opencv.jar                         (the JAR)
  native/
    libopencv_java490.so             (Linux)
    libopencv_java490.dylib          (macOS)
    opencv_java490.dll               (Windows)

src/main/resources/haarcascades/
  haarcascade_frontalface_default.xml
```

The cascade XML ships with every OpenCV installation.  Common locations:
- `/usr/share/opencv4/haarcascades/` (Linux)
- `/usr/local/share/opencv4/haarcascades/` (macOS/Homebrew)
- `C:\opencv\build\etc\haarcascades\` (Windows)

#### 3. Build

```bash
mvn clean package
```

---

## Running

```bash
# Linux / macOS
java -Djava.library.path=lib/native -jar target/PrivacyGuard.jar

# Or use the helper script
chmod +x scripts/run.sh && ./scripts/run.sh

# Windows (PowerShell)
java -Djava.library.path=lib\native -jar target\PrivacyGuard.jar
```

---

## How It Works

```
Webcam
  │
  ▼  (15 fps)
CameraService ──────────────────────────────────────────────────────────┐
  │  grab Mat frame                                                       │
  ▼                                                                       │
FaceDetectionService                                                     │
  │  cvtColor → equalizeHist → detectMultiScale (Haar)                   │
  │  returns int faceCount                                                │
  ▼                                                                       │
FrameResult(frame, faceCount, privacyActive = faceCount > 1)             │
  │                                                                       │
  ├── SessionManager.recordSnapshot(faceCount)  ← in-memory only         │
  │                                                                       │
  └── Listeners notified ──────────────────────────────────────────────►─┘
        │
        ▼ SwingUtilities.invokeLater
      CameraPanel.update(result)
        │
        ├── privacyActive == false  →  paint live frame (scaled)
        └── privacyActive == true   →  paint full black + warning text
```

### Privacy Screen Logic

```java
boolean shouldBlur = faceCount > 1;
```

When `faceCount > 1` the `CameraPanel` stops painting the live frame and
renders a pulsing black overlay instead.  The live frame is still captured
and the face count is still evaluated every cycle — the moment only one
(or zero) faces are present the live feed resumes automatically.

### Memory / Data Lifecycle

```
Session start  →  SessionManager.startSession()  →  counters reset to 0
  │
  │  per frame: recordSnapshot()  →  ArrayList<FaceSnapshot> (RAM only)
  │             capped at 10 000 entries (~320 KB max)
  │
Session stop / window close / JVM shutdown hook
  └─►  SessionManager.endSession()
         │
         └─►  clearData()  →  list cleared, counters zeroed, GC'd
                               NOTHING written to disk / network
```

---

## Configuration

All tunable constants live as named `private static final` fields — edit
and rebuild:

| Class | Constant | Default | Description |
|---|---|---|---|
| `CameraService` | `TARGET_FPS` | `15` | Capture rate |
| `CameraService` | `CAMERA_INDEX` | `0` | Webcam device index |
| `CameraService` | `FRAME_WIDTH/HEIGHT` | `640×480` | Resolution hint |
| `FaceDetectionService` | `SCALE_FACTOR` | `1.1` | Pyramid scale |
| `FaceDetectionService` | `MIN_NEIGHBOURS` | `4` | Detection sensitivity |
| `FaceDetectionService` | `MIN_FACE_PX` | `60` | Min face size (px) |
| `SessionManager` | `MAX_SNAPSHOTS` | `10 000` | In-memory history cap |

---

## Troubleshooting

**`Failed to load OpenCV native library`**
- Check that `-Djava.library.path` points to the directory containing
  `libopencv_java490.so` (Linux) / `.dylib` (macOS) / `.dll` (Windows).
- Verify the JAR version matches the native lib version.

**`Cannot open webcam (device index 0)`**
- Another application may have the camera open.
- On Linux, check `ls /dev/video*` and adjust `CAMERA_INDEX` if needed.
- On macOS/Windows, grant camera permissions to the JVM.

**`Haar cascade classifier failed to load`**
- Copy `haarcascade_frontalface_default.xml` to the working directory, or
  to `src/main/resources/haarcascades/` before building.

**Too many false positives / missed faces**
- Increase `MIN_NEIGHBOURS` (fewer false positives, may miss real faces).
- Decrease `SCALE_FACTOR` closer to 1.05 (slower but more thorough).
- Ensure good, even lighting — histogram equalisation helps but is not magic.

---

## License

MIT — free to use, modify, and distribute.
