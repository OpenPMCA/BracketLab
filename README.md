# BracketLab

Exposure bracketing for Sony cameras with PlayMemories Camera Apps (PMCA): 3, 5, 7 or 9 frames, a third of a stop to 3 stops apart, for HDR and tricky light. Installs with [Sony Open PMCA](https://github.com/OpenPMCA/Sony-Open-PMCA).

Package `org.openpmca.bracketlab` · version 0.1.0 · Android API 10.

![Setup](docs/setup.png)
![Running](docs/running.png)

## Settings

| Setting | Values |
|---|---|
| Frames | 3, 5, 7, 9 |
| Step | 0.3, 0.7, 1, 1.3, 1.7, 2, 3 EV |
| Order | 0 − +, − 0 +, + 0 − |
| Timer | Off, 2, 5, 10 s before the first frame |
| Method | EV: exposure compensation, in P, A or S. Shutter: shutter speed in M, for brackets wider than the camera's ±3 or ±5 EV |

The tiles show each frame from dark to bright. The pill at the top turns red when the bracket is wider than the camera's exposure compensation; switch Method to Shutter to reach further.

With Shutter, the camera is put in M and keeps its own aperture and ISO; set them before you start. Each frame waits for the camera to confirm the new shutter speed before it is taken. Picture review is off during a run. Exposure goes back to where it was when the run ends or is stopped.

![Countdown](docs/countdown.png)

## Keys

| Key | Does |
|---|---|
| Left, right | Choose a setting |
| Up, down, dials | Change it |
| Shutter or centre | Start |
| Half-press | Focus |
| MENU | Stop a run, or exit |

## Install

```bash
python3 build.py
```

Set the camera to **USB Connection → MTP**, open **Applications** in Sony Open PMCA, choose `build/bracketlab-0.1.0.apk` and install. Or install BracketLab from the OpenPMCA section of the app list.

## Develop

```bash
./test.sh     # host tests
./render.sh   # screens to build/shots, and the launcher icon
```

`build.py` needs a JDK 17 and Android build-tools plus the API 10 `android.jar`. By default it uses the ones in an [Open-PMCA-Tweak-Framework](https://github.com/OpenPMCA/Open-PMCA-Tweak-Framework) checkout next to this folder; set `ANDROID_BUILD_TOOLS` and `ANDROID_PLATFORM_JAR` otherwise. Sony's classes are reached by reflection, so none are needed to build.

## Credits and licence

MIT, see `LICENSE`. The shutter-speed bracketing follows the approach of [BetterManual](https://github.com/obs1dium/BetterManual) by obs1dium; the Sony camera API as documented by [OpenMemories Framework](https://github.com/ma1co/OpenMemories-Framework) by ma1co. No code of theirs is included.

BracketLab is independent and is not affiliated with or endorsed by Sony.
