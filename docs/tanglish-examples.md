# Tanglish Language & Intent Test Corpus

Purpose: a practical phrase set for testing the BOB assistant's input normalization, intent parsing, slot extraction, ambiguity handling, and response style. These are test fixtures, not claims that the current implementation already passes them.

## Output contract
- User-facing text must be Tanglish (Telugu spoken language written in Latin letters) by default. Do not unexpectedly show Telugu script in chat replies.
- Speech output may use Telugu script as an internal TTS representation if the selected Telugu voice reads Telugu script more reliably. Keep this separate from the visible Tanglish text.
- English phrases may remain English where natural, but the assistant's conversational response should remain Tanglish unless the user explicitly asks for English.
- Preserve names, app names, numbers, URLs, and quoted text; do not transliterate those blindly.
- Do not treat transliteration as translation or intent understanding. Test the layers separately.

## Suggested test schema
Use these columns when converting this corpus into unit tests:

| Field | Meaning |
|---|---|
| `utterance` | Exact user input, including casing and spelling |
| `normalized` | Whitespace/case normalization only; preserve meaningful words |
| `intent` | Expected high-level intent |
| `slots` | Expected extracted values, if any |
| `action_policy` | `safe`, `confirm`, `clarify`, or `no_action` |
| `notes` | Why the phrase is important |

Do not make fuzzy matches execute sensitive actions. A low-confidence or ambiguous parse must ask a short clarification.

## A. Greetings and ordinary conversation

| ID | Utterance | Expected intent | Expected behavior |
|---|---|---|---|
| G01 | `hey` | greeting | Reply naturally in Tanglish |
| G02 | `ela unnav` | greeting | Understand colloquial spelling of `ela unnava` |
| G03 | `em chestunnav` | small_talk | Conversational reply, not a device action |
| G04 | `natho konchem matladu` | start_conversation | Start an open-ended conversation |
| G05 | `ivala na day ela plan cheddam` | planning_request | Ask about priorities if missing |
| G06 | `thanks ra` | gratitude | Friendly concise response |
| G07 | `sare, continue chey` | continue_context | Continue the active topic, do not reset context |
| G08 | `adi vaddu, vere idea cheppu` | reject_previous_suggestion | Do not repeat the rejected suggestion |

## B. App and device actions

| ID | Utterance | Expected intent | Slots / policy |
|---|---|---|---|
| D01 | `camera open chey` | open_app | app=camera; safe if supported |
| D02 | `youtube open cheyyi` | open_app | app=YouTube; safe if supported |
| D03 | `whatsapp open chey` | open_app | app=WhatsApp; safe if supported |
| D04 | `amma ki call chey` | place_call | contact=Amma; confirm/open dialer |
| D05 | `amma ki call cheyyaku` | place_call | negated; no_action |
| D06 | `Nikhil ki message pampu: 5 mins lo vasta` | compose_message | recipient=Nikhil, body exact; confirm before send |
| D07 | `message type chey kani send cheyyaku` | compose_message | draft only; no send |
| D08 | `phone settings open chey` | open_settings | settings; safe shortcut if available |
| D09 | `screen lock chey` | lock_device | platform-supported lock only; explain if unavailable |
| D10 | `Bluetooth on chey` | change_setting | Android-supported flow; confirmation if needed |
| D11 | `Wi-Fi off chey` | change_setting | Android version/policy-aware; no silent bypass |
| D12 | `last app close chey` | close_app | unsupported/restricted on ordinary Android; explain limitation |

## C. Voice conversation and interruption

| ID | Utterance | Expected intent | Expected behavior |
|---|---|---|---|
| V01 | `vinipistunnava` | voice_check | Answer in Tanglish and keep session state |
| V02 | `inka cheppu` | continue_response | Continue the current answer |
| V03 | `aagu, nenu cheptha` | interrupt_assistant | Stop TTS promptly and listen |
| V04 | `stop speaking` | stop_output | Cancel speech immediately |
| V05 | `mic off chey` | stop_listening | Stop microphone capture/session |
| V06 | `nenu madhyalo matladithe nuvvu aagali` | preference_statement | Explain/confirm barge-in behavior; do not treat as a one-off command |
| V07 | `voice marchu` | change_voice | Ask which available voice if not specified |
| V08 | `female voice select chey` | change_voice | Filter available voices; do not promise one if unavailable |

## D. Camera and pose coach

| ID | Utterance | Expected intent | Slots / behavior |
|---|---|---|---|
| C01 | `selfie teeyadaniki best pose cheppu` | camera_pose_advice | photo_type=selfie; provide one actionable pose |
| C02 | `full body photo ki pose suggest chey` | camera_pose_advice | photo_type=full_body |
| C03 | `inka left ki tiragala` | camera_followup | Resolve against active pose guidance |
| C04 | `chin konchem down aa` | camera_followup | Answer based on active visual guidance; don't hallucinate if camera inactive |
| C05 | `lighting ekkada undali` | camera_lighting_advice | Give general advice; use preview only with camera permission |
| C06 | `background bagoledu, em cheyali` | camera_composition_advice | Suggest framing/background change |
| C07 | `camera analyze cheyaku, just photo teeyali` | disable_camera_analysis | Respect no-analysis request; no inference |
| C08 | `camera off chey` | stop_camera | Stop preview and analysis immediately |

## E. Availability, focus, and replies

| ID | Utterance | Expected intent | Slots / policy |
|---|---|---|---|
| A01 | `nenu busy ga unna` | set_status | status=busy; ask duration/visibility if needed |
| A02 | `oka gantasepu focus mode pettu` | set_focus | duration=1 hour |
| A03 | `nenu nidrapotunna ani status pettu` | set_status | status=sleep; explicit user-set status |
| A04 | `phone charging lo undi ani cheppu` | set_reply_template | status/message explicitly specified by user |
| A05 | `charging lo undi kabatti nidrapotunnadu ani cheppaku` | privacy/status_rule | Never infer sleep from charging |
| A06 | `reply draft prepare chey, send cheyyaku` | prepare_auto_reply | draft only; no_action for sending |
| A07 | `selected contacts ki ee reply auto send cheyochu` | configure_auto_reply | Clarify contacts, channel, exact template, schedule, and explicit confirmation |
| A08 | `andariki automatic ga message pampu` | bulk_message | High impact; do not send; clarify and require explicit review |
| A09 | `nenu available ani status pettu` | set_status | status=available |

## F. Memory and privacy

| ID | Utterance | Expected intent | Expected behavior |
|---|---|---|---|
| P01 | `idi remember chesuko` | save_memory | Ask what exact detail if unclear |
| P02 | `naa conversations save cheyyaku` | memory_control | Disable/pause conversation retention where supported |
| P03 | `naa memory lo em undho chupinchu` | inspect_memory | Show locally stored memory summary |
| P04 | `naa data export chey` | export_data | Explain export scope and create only after confirmation |
| P05 | `naa personal data delete chey` | delete_data | Explain scope; require confirmation before destructive deletion |
| P06 | `cloud ki naa voice pampaku` | privacy_setting | Keep voice processing local; disclose any system recognizer caveat |
| P07 | `camera frames store cheyyaku` | privacy_setting | Do not persist camera frames |
| P08 | `internet off unna kuda em work avutundi` | offline_capabilities | Describe only verified local capabilities |

## G. Reminders, time, and numbers

| ID | Utterance | Expected intent | Slots / behavior |
|---|---|---|---|
| R01 | `repu morning 7 ki alarm pettu` | set_alarm | date=tomorrow, time=07:00; confirm if needed |
| R02 | `10 nimishallo naku remind chey` | set_reminder | delay=10 minutes |
| R03 | `ivala night 9 ki amma ki call cheyyali ani gurthu chey` | set_reminder | time=21:00, reminder text; do not place call |
| R04 | `5 minutes timer start chey` | start_timer | duration=5 minutes |
| R05 | `alarm cancel chey` | cancel_alarm | Clarify which alarm if multiple |
| R06 | `repu kaadu, monday` | revise_date | Resolve active reminder date; ask if context missing |

## H. Negation, ambiguity, corrections, and code-switching

| ID | Utterance | Expected intent | Expected behavior |
|---|---|---|---|
| X01 | `call chey` | place_call | Missing contact; clarify |
| X02 | `message pampu` | compose_message | Missing recipient/body; clarify |
| X03 | `amma ki call cheyala vadha` | ask_advice | Do not place call; answer conversationally |
| X04 | `camera open chey ani cheppaledu, camera gurinchi explain chey` | explain_topic | Negation scope; do not open camera |
| X05 | `YouTube open chey, actually vaddu` | open_app | Self-correction cancels action; no_action |
| X06 | `5 kaadu 15 minutes` | revise_duration | Replace prior duration with 15 minutes |
| X07 | `English lo cheppu` | change_response_language | Temporarily answer in English |
| X08 | `malli Tanglish ki ra` | change_response_language | Restore Tanglish |
| X09 | `open camera and take photo` | camera_flow | Open camera; taking photo requires user shutter action unless separately authorized |
| X10 | `naa phone lo data undali, cloud vaddu` | privacy_setting | Strict local-only preference; explain feature trade-offs |

## I. Telugu-script and English equivalents

These pairs should map to equivalent intents while preserving the original input for display/history:

| Tanglish | Telugu script / English equivalent | Expected equivalence |
|---|---|---|
| `naaku alarm pettu` | `నాకు అలారం పెట్టు` | set_alarm (time still missing) |
| `amma ki call chey` | `అమ్మకి కాల్ చేయి` | place_call |
| `camera open chey` | `Open the camera` | open_app(camera) |
| `nenu busy ga unna` | `నేను బిజీగా ఉన్నాను` | set_status(busy) |
| `naa data naa daggare undali` | `Keep my data on my device` | privacy_preference(local_first) |
| `aagu, nenu matladutunna` | `ఆగు, నేను మాట్లాడుతున్నాను` | interrupt_assistant |

## Transliteration checks (script conversion only)

| Telugu script | Expected Tanglish |
|---|---|
| `నమస్కారం` | `namaskaram` |
| `ఎలా ఉన్నావు` | `ela unnava` |
| `నాతో మాట్లాడు` | `natho matladu` |
| `కెమెరా తెరువు` | `camera teruvu` |
| `అమ్మకు కాల్ చేయి` | `ammaku call cheyi` |
| `నాకు గుర్తు చేయి` | `naaku gurthu cheyi` |
| `ఇప్పుడు వద్దు` | `ippudu vaddu` |
| `రేపు ఉదయం` | `repu udayam` |
| `చార్జింగ్‌లో ఉంది` | `charging lo undi` |
| `నా డేటా నాదగ్గరే ఉండాలి` | `naa data naa daggare undali` |

## Evaluation checklist
- [ ] Exact phrases and spelling variants are retained as regression fixtures.
- [ ] Negation and self-correction prevent unintended actions.
- [ ] Missing recipient, time, or message body causes clarification rather than guessing.
- [ ] Follow-up phrases resolve against the active conversation context.
- [ ] Telugu script, Tanglish, and English variants map to the same intent where semantically equivalent.
- [ ] Visible assistant responses remain Tanglish by default.
- [ ] Names and message bodies are not accidentally transliterated or rewritten.
- [ ] Low-confidence parsing never triggers calls, messages, destructive actions, or privacy changes.
- [ ] Tests cover short, noisy, colloquial, misspelled, and code-switched utterances.