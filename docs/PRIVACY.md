# BOB privacy and data flows

BOB has **no internet permission**. The manifest removes `INTERNET` and `ACCESS_NETWORK_STATE` even if a library adds them, and CI fails if the APK asks for an unexpected permission. BOB itself therefore cannot open a network connection. There are no API keys, cloud SDKs, analytics or telemetry.

| Data | Where it goes |
|---|---|
| Chat history, memory, settings | One AES-GCM file on the phone; the key stays in Android Keystore. Backup and device transfer are disabled. |
| Microphone audio | Android's on-device recognizer only (Android 12+). No fallback to the default, possibly online, recognizer. |
| Reply text to be spoken | The phone's text-to-speech engine, using only voices marked as not needing a network. |
| On-device model | Runs inside BOB from a file you download yourself. Sees your message, recent chat and saved memories; none of it leaves the phone. |
| Contacts | Read on the phone when a command names a person. Not copied or stored, apart from names appearing in chat history. |
| SMS | Sent by Android's SmsManager through the mobile network to the recipient. Carrier charges apply. |
| WhatsApp messages | Typed and sent inside the WhatsApp app, which uses its own network and privacy terms. |
| Calls, media search, share, export | Handed to the app you chose. Export writes an **unencrypted** file where you pick. |

The speech recognizer and speech engine are other apps with their own permissions and privacy settings. BOB cannot verify what they do internally.

Any future network feature must be optional, off by default, explained here first and enabled by the owner.
