# Pendant — version 1.0.0

A small badge that hangs from a short thread just below the front camera
punch-hole, visible over every app and on the home screen. It sways like a
real pendant when the phone is tilted or shaken.

Built only on the Android framework, with no external libraries, so the
install file is tiny and the build never breaks on a missing library.

---

## 1. Get the install file

The app is compiled automatically in the cloud, so nothing has to be
installed on a computer.

1. Push this project to a repository on GitHub.
2. Open the **Actions** tab. The job **Build APK** starts on its own.
   It takes about three minutes.
3. Open the **Releases** page of the repository. The newest release holds a
   file named `Pendant-v1.0.0-buildN.apk`.

Open that Releases page in the phone's browser and tap the `.apk` file to
download it. The build can also be started by hand from the Actions tab with
the **Run workflow** button.

## 2. Install and switch on

1. Tap the downloaded `.apk`. If the phone asks, allow installing apps from
   the browser, then tap Install.
2. Open **Pendant**.
3. Tap **Grant permission**. The phone opens its *Display over other apps*
   screen — turn the switch on for Pendant and come back.
4. Turn on **Show pendant on all screens**.

The badge now appears under the camera. A permanent, silent notification
keeps it alive; it carries a **Turn off** button.

## 3. Line it up with the camera

Every phone has its cut-out in a slightly different place, so three sliders
in **Position and size** do the fitting:

| Setting | What it does |
| --- | --- |
| Move left / right | shifts the thread sideways, in case the camera is not exactly centred |
| Distance from top of screen | where the thread begins — raise it until the thread touches the bottom edge of the camera |
| Thread length | how far the badge hangs below the camera |
| Overall size | scales thread, badge and text together |

**Detect camera position** measures the screen's cut-out and sets the
distance automatically. It is a starting point; the slider gives the last
millimetre.

## 4. The two badge styles

**Text** — type a full name, then choose a font style, text size, text
colour, background colour and how transparent that background is.

**Picture** — choose any photo, avatar or logo from the phone. It is copied
into the app at a small size and cropped either to a circle or to a rounded
pill. The original picture can be moved or deleted afterwards without
affecting the badge.

A thin outline around the badge can be switched on or off, and the thread
has its own colour.

## 5. Movement

| Mode | Behaviour |
| --- | --- |
| Follow phone movement | the accelerometer feeds a damped pendulum equation, so the badge leans into a tilt, overshoots and settles |
| Gentle sway | a slow, even sway that needs no sensor |
| No movement | hangs perfectly still |

**Swing strength** scales how far it travels. The swing is capped at 30°, so
the badge can never slide out of its own window.

A longer thread swings more slowly, exactly as a real one does, because the
natural frequency is worked out from the thread length. Movement stops while
the screen is off, and the badge is never touchable, so taps always reach the
app underneath.

## 6. Changing the version number

Edit `app/build.gradle`:

```
versionCode 2
versionName "1.1.0"
```

The number shown under the app name, the release tag and the file name all
follow that one line.

## Project layout

```
app/src/main/java/com/ashif/pendant/
    MainActivity.java     settings screen, live preview, sliders
    OverlayService.java   the floating window, foreground service
    PendantView.java      drawing and the pendulum physics
    Prefs.java            every setting in one place
    BootReceiver.java     comes back after a restart
.github/workflows/
    build-apk.yml         cloud build and release
```

**Minimum Android version:** 6.0 · **Permissions:** display over other apps,
foreground service, notification, restart. No camera, no location, no
internet.
