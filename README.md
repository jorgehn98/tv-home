# tv-home

A small, fast home screen for Android TV, plus scripts to turn off what you don't use and undo it.

![The home screen: the time, the weather and four apps](docs/home.png)

Four apps, the time and the weather. One step below, the rest of your apps and the HDMI inputs. There are no ads, recommendations or accounts. The app is plain Java, with no libraries and no Gradle.

> [!WARNING]
> **This has only been tried on one television: a Xiaomi `MiTV-MOOQ0` with Android TV 10.** The scripts have also been tried on an Android 14 emulator. They need debugging enabled on the television and they turn off parts of its system. Nothing is deleted and there is a script to undo it, but you use it at your own risk.

## What it changes on the television

Each step is separate, and you can stop after any of them. `apply.sh` writes down how things were before touching them.

| Step | What it does | What you lose |
|---|---|---|
| `home` | Installs this home screen and turns off Google's (`com.google.android.tvlauncher`) | Google's recommendations and channels |
| `clock` | Shows a clock with the weather after 5 minutes without use, and puts the television in standby one hour later. Neither happens while an app says it is playing | Your current screen saver and timers |
| `off android-tv` | Turns off recommendations, Google's screen saver, voice, error reports and printing | **Searching by voice and the microphone button** |
| `off xiaomi` | Turns off control from Xiaomi phones, Miracast and the manual | Showing the screen of a phone on the television |
| `off chromecast` | Turns off Chromecast, and stops Spotify from staying open in the background | **The Cast button of your phone** |
| `off xiaomi-updates` | Turns off Xiaomi's updater | **System updates, security ones included** |

The lists are in [`packages/`](packages), with one line about each package. Edit them, or add your own `packages/<name>.txt`. Do not add a package if you don't know what it does: some of them keep the television working.

It also keeps **one app open at a time**: opening one closes the others in the background, and for the first five minutes after starting it closes the ones that open by themselves. If you leave a music app, the music may stop. From Android 14 on, the system no longer lets an app close others, so this part does nothing there.

It does not change the logo or the animation of the television when it starts, and it does not claim to make it start sooner.

## What you need

- Linux or macOS with `bash` and `zip`. It has only been tried on Linux.
- A JDK, 17 or newer (tried with 21).
- The Android SDK with `platform-tools`, a platform and its build tools (tried with 36 and 37):
  `sdkmanager 'platform-tools' 'platforms;android-36' 'build-tools;36.0.0'`
- `adb`, from `platform-tools`, in your `PATH`.
- A key to sign the app. If you have never built an Android app, `build.sh` tells you how to make one.

On the television, enable debugging: in *Settings → Device Preferences → About*, press *Build* seven times, and then turn on *USB debugging* in *Developer options*. The names change from one television to another, and so does whether that also opens debugging over the network, which is what you need if you don't connect a cable. **Turn it off when you finish**: while it is on, anyone on your network can ask for access.

## Install

```sh
git clone https://github.com/jorgehn98/tv-home.git
cd tv-home
cp config/apps.example.txt config/apps.txt      # then put your apps in it
cp config/place.example.txt config/place.txt    # then put your place in it

export ANDROID_HOME=~/Android/Sdk               # wherever yours is
export JAVA_HOME=/path/to/jdk                   # only if javac is not in your PATH
./build.sh

./apply.sh 192.0.2.10 home                      # the address of your television
./apply.sh 192.0.2.10 clock
./apply.sh 192.0.2.10 off android-tv xiaomi
```

The first time, the television asks on its screen whether to accept your computer. Before going on after `home`, press the home button and check that everything you use opens.

**Wait 15 seconds before restarting the television or cutting its power.** Android takes a while to save these changes, and loses them if it is turned off before.

The note of how your television was stays in `state/`. Keep it: `restore.sh` needs it.

> [!CAUTION]
> **Never uninstall this app from the television, or with `adb uninstall`.** Google's home screen is still turned off, and you would be left without any. Use `./restore.sh`, which turns Google's on first. If debugging is off by then and you can't reach the settings, a factory reset may be the only way back.

## Make it yours

- **Apps:** `config/apps.txt`, one package per line. The first four go on the main screen. Without that file, every app appears in alphabetical order.
- **Weather:** `config/place.txt`, with `latitude, longitude`. Without that file there is no weather, and the app never connects to the internet.
- **Language:** English and Spanish, in `res/values*/strings.xml`. The letters are cut down to those of Western Europe; other alphabets use the system font.
- **Times of the clock:** in `clock`, in `apply.sh`.

After changing `config/` or the code, run `./build.sh` and `./apply.sh <address> home` again.

Both files go inside the APK. **Do not share the APK you build**: it says where you live and which apps you use. Git ignores both files, `state/` and `out/`.

To sign with a key of your own, set `KEYSTORE` and `KEYSTORE_PASS`. The key and its store must have the same password. **Keep the key**: Android only updates an app signed with the same one. If you lose it, `apply.sh home` fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; run `./restore.sh` first, and then install again.

## Undo it

Turn debugging on again if you had turned it off, and:

```sh
./restore.sh 192.0.2.10
```

It turns on again what `apply.sh` turned off, puts the settings back to the values they had, and checks that the previous home screen answers before uninstalling this one. What you had already turned off yourself stays off.

To turn on just one thing, such as Chromecast:

```sh
adb connect 192.0.2.10
adb -s 192.0.2.10:5555 shell pm enable com.google.android.apps.mediashell
```

### Without the note

If you have lost `state/`, this brings Google's home screen back:

```sh
adb connect 192.0.2.10
adb -s 192.0.2.10:5555 shell pm enable com.google.android.tvlauncher
adb -s 192.0.2.10:5555 shell cmd package set-home-activity com.google.android.tvlauncher/.MainActivity
```

Press the home button. Once Google's appears, wait 15 seconds and remove this one with `adb -s 192.0.2.10:5555 uninstall si.jorgex.home`. **Never uninstall it before**, or the television is left without a home screen. `adb -s 192.0.2.10:5555 shell pm list packages -d` shows what is still off, and `pm enable <package>` turns it on. If you ran `off chromecast` and have Spotify, `cmd appops set com.spotify.tv.android START_FOREGROUND default` gives it back its permission. The screen saver and the timers are in the settings of the television.

If you can't get in with `adb` either, a factory reset brings back everything that was turned off, and erases your apps and accounts.

## Good to know

- The app of the TV aerial is usually the one that shows the HDMI inputs too. Don't turn it off even if you don't watch any channels.
- If your home screen is not `com.google.android.tvlauncher`, as on Google TV, `apply.sh home` stops without changing anything. You can insist with `LAUNCHER=<package>`, but nobody has tried it.
- `./test/run.sh` tries both scripts against a false `adb`, without a television.

## Licences

The code is under the [MIT licence](LICENSE).

- **Letters:** [Inter](https://github.com/rsms/inter) 4.001, by The Inter Project Authors, under the [SIL Open Font License 1.1](licenses/Inter-OFL.txt). It is cut down with `tools/font.py`.
- **Weather:** data by [Open-Meteo.com](https://open-meteo.com/), under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The temperature is rounded and the weather code is turned into a word and a drawing. Their licence asks to be named wherever the data appears, so please leave that line on the screen. The [free service](https://open-meteo.com/en/terms) is only for non-commercial use, with fewer than 10,000 requests a day. The app asks every half hour while the home screen or the clock is showing, or every minute after a failure, and Open-Meteo receives your IP address and the place you wrote.

This project has nothing to do with Xiaomi, Google or the apps it mentions.
