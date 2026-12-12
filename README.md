# Voice Khata — ভয়েস খাতা

A small Bangla account book for shopkeepers. Tap the mic, say what happened,
and the entry is saved.

> "রহিম বাকি ৫০০ টাকা" — Rahim took 500 taka on credit
> "আজ বিক্রি ২০০০" — today's sale is 2000
> "করিমকে ৩০০ টাকা ধার দিলাম" — lent Karim 300 taka

The app understands the four things a shop khata needs:

| Type | Meaning |
|------|---------|
| বাকি (baki) | credit given to a customer |
| বিক্রি (bikri) | sale |
| জমা (joma) | payment received |
| খরচ (khoroch) | expense |

Amounts can be spoken in Bangla digits, English digits, or words —
"পাঁচশো", "দুই হাজার", "এক লাখ" all work. Before saving, the app shows
what it heard so you can fix the name, amount, or type.

## Features

- Voice entry in Bangla (bn-BD), with a confirmation form before saving
- Manual entry with big buttons, made for quick use at the counter
- Today's totals at the top: sale, credit, received, expense
- Per-person due amount (বাকি − জমা) shown next to their entries
- Search by name, tap an entry to edit, long-press to delete
- Monthly report screen: sale, credit, received and expense per month,
  with simple bars and a month picker
- Optional daily reminder (9 AM) listing who still owes baki and how much
- Backup to a JSON file (save it anywhere, or share it), and import it
  back on the same phone or a new one
- Export the whole khata as CSV through the share sheet
- Works offline; entries stay on the phone, no account, no server

## Download

Get the APK from the [Releases](https://github.com/tunnabri-ops/voice-khata/releases)
page, copy it to the phone, allow "Install unknown apps" for your file
manager, and install. Android 7.0 (API 24) or newer.

## Honest limits

- Voice recognition uses the phone's built-in speech service (usually
  Google's). On most phones that needs internet, and how well Bangla works
  depends on the phone. If voice is unavailable, the app falls back to
  manual entry.
- The APK is signed with a debug key, not a Play Store release key.
- Entries are stored only on the device. Uninstalling the app deletes the
  khata, so take a backup file now and then if the numbers matter. There
  is no cloud backup yet; the backup file is yours to keep safe.
- Importing a backup replaces the current khata (the app asks first and
  shows how many entries the file holds).
- The reminder is an inexact daily alarm, so it can arrive a little after
  9 AM, and some phones delay alarms for battery saving. On Android 13+
  it needs notification permission; without it the reminder stays off.
- This build was compiled and unit-tested, but not tested on a physical
  phone by the developer yet. Reports from real use are welcome.

## Build from source

Needs JDK 17 and an Android SDK with platform 34 and build-tools 34.0.0.
No Gradle; the build is a small script around aapt2, javac, and d8.

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./run-tests.sh    # unit tests (parser, report, backup)
./build-apk.sh    # produces VoiceKhata.apk
```

GitHub Actions builds the same APK on every push and attaches it to the
release when a `v*` tag is pushed.

## Layout

- `src/com/voicekhata/app/KhataParser.java` — turns a spoken sentence into
  name + type + amount (pure Java, unit-tested in `tests/`)
- `src/com/voicekhata/app/Report.java` — monthly totals and outstanding dues
- `src/com/voicekhata/app/Backup.java` — backup file format, export and import
- `src/com/voicekhata/app/MainActivity.java` — the main screen
- `src/com/voicekhata/app/ReportActivity.java` — the monthly report screen
- `src/com/voicekhata/app/DueReminder.java` — the daily baki reminder alarm
- `src/com/voicekhata/app/EntryStore.java` — local storage

## License

MIT. See [LICENSE](LICENSE).
