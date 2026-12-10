# Apex Racer

A 3D car racing game for Android. It runs on a small OpenGL ES 3.0 engine written for this
project. No Unity, no Unreal, no game engine runtime. The APK is about 62 KB.

## Install from GitHub

1. Open the release page: **https://github.com/djbabu1cc-boop/apex-racer/releases/latest**
2. Tap **ApexRacer.apk** to download it.
3. Open the file. Android asks to allow installs from that app: allow it.
4. Tap **Install**.

Needs Android 7.0 (API 24) or newer and OpenGL ES 3.0. All phones from about 2014 on have it.
The game runs offline. It has no ads and no internet permission.

The APK is built and attached to the release page by GitHub Actions (see
`.github/workflows/build.yml`). Every push to `main`, or a manual run of the workflow,
replaces the file on the `latest` release.

## What is in the game

- **5 cars** with different top speed, acceleration and grip. Buy them with coins.
- **6 circuits** with different themes: harbour, desert, alpine snow, sunset, night bay, grand circuit.
- **12 career levels**. Each level asks for a finishing place (top 3, then top 2, then 1st).
  Win to unlock the next level.
- **3 modes**: Career, Quick Race (any circuit, 1-5 laps, 1-7 rivals), Time Trial (solo).
- **Rivals on a racing line** that brake for corners, take the inside line and use light
  catch-up so the pack stays close.
- **Live HUD**: speedometer, gear, lap counter, position, race time, best lap, nitro bar,
  minimap with rival dots, countdown.
- **Controls**: on-screen gas / brake / nitro buttons and left-right pads, or tilt steering
  (Settings). Nitro boost with a recharge bar.
- **Progress saved**: coins, unlocked levels, owned cars, best lap per circuit.
- **Graphics**: sky with clouds and sun, distance fog, sun specular and fresnel on car paint,
  contact shadows, kerbs, guardrails, grandstands with a crowd, start gantry, trees/rocks/
  cacti per theme, mountains. All textures are made on the phone at start-up.

## What the game does not have

- Sound. There is no audio yet.
- Real-world photoreal graphics. It is a clean stylised 3D look, not a photo. A photoreal
  look needs a large engine and heavy assets; this APK is 62 KB.
- Online play, ads, accounts, or any network access.

## Build from source

Needs JDK 17 and an Android SDK with platform 34 and build-tools 34.0.0. No Gradle.

```bash
cd apexracer
JAVA_HOME=/path/to/jdk17 ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
```

The script compiles resources with `aapt2`, compiles Java with `javac`, converts to DEX with
`d8`, then zips, aligns and signs the APK. Output: `apexracer/dist/ApexRacer.apk`.

The first build makes `keystore.jks` next to the script. Keep that file: an update signed
with a different key cannot install over the old app. The workflow keeps one key in the
Actions cache for the same reason. `keystore.jks` is not in this repo, and must not be added.

## Project layout

```
.github/workflows/build.yml    builds the APK and puts it on the release page
apexracer/
  AndroidManifest.xml          app id, fullscreen landscape activity
  build.sh                     aapt2 + javac + d8 + zipalign + apksigner
  res/drawable/ic_launcher.xml vector app icon
  src/com/freebuff/apexracer/
    MainActivity.java          screens: menu, career, quick race, garage, settings, pause, results
    HudView.java               race HUD + touch controls (Canvas)
    Renderer.java              GL renderer, camera, draw order, HUD snapshot
    Shaders.java               GLSL ES 3.0 shaders (objects, road, sky, shadows)
    Shader.java, Mesh.java, MeshBuilder.java   small GL helpers
    Textures.java              procedural textures (asphalt, ground, crowd, chequer, shadow)
    Track.java                 closed spline, arc-length sampling, nearest point, curvature
    TrackArt.java              road, kerbs, walls, ground, props, stands, start gate, mountains
    CarModel.java              car body/cabin/wheels/lights meshes
    Car.java                   player physics, wall contact, lap crossing
    Race.java                  rivals, collisions, timing, standings, rewards
    Levels.java                car specs, circuit definitions, career table
    Input.java, Prefs.java, MathX.java
preview/                       desktop software renderer used to check the scene without a phone
  android/, com/...            stubs for the few Android calls the game makes
```

## How this build was checked

- **Race logic, headless:** a simulation drives the player with an autopilot on all 6 circuits
  and both extreme cars. It checks: no NaN, the car never leaves the walls, every race
  finishes with exactly the right lap count, lap times are sane, standings are ordered.
- **Scene geometry and shading:** rendered offline with `preview/`, a Java software rasteriser
  that eats the same mesh data and repeats the shader maths. The pictures are close to the
  phone image, but not identical: the phone adds MSAA, contact shadows and a glow on the lights.
- **Not tested on a phone or emulator.** The build machine has no Android device and no
  hardware acceleration. The menus, touch pads and HUD are compiled but have not been seen
  running. If something looks wrong on your phone, open an issue and say what you see.
