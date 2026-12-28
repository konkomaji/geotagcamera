# Languages of the app

English is built into the app. Every other language is one text file, and the exact text of every file is in this folder.

| Code | Language | File |
|---|---|---|
| `bn` | Bengali (India) | `bn.json` |
| `de` | German | `de.json` |
| `es` | Spanish | `es.json` |
| `fr` | French | `fr.json` |
| `id` | Indonesian | `id.json` |
| `it` | Italian | `it.json` |
| `ja` | Japanese | `ja.json` |
| `ko` | Korean | `ko.json` |
| `pt-BR` | Portuguese (Brazil) | `pt-BR.json` |
| `ru` | Russian | `ru.json` |
| `ta` | Tamil | `ta.json` |
| `tr` | Turkish | `tr.json` |
| `vi` | Vietnamese | `vi.json` |
| `zh-CN` | Chinese (Simplified) | `zh-CN.json` |

## How it works

1. The app's code holds the English text: `tr("Take a photo")`. That text is also the key in the files here.
2. `python site/tools/lang.py extract` collects every text from the code into `_template.json`.
3. `python site/tools/lang.py check` compares each language with the code: nothing missing, the same `{0}` values, the right plural forms, product names unchanged.
4. `python site/tools/lang.py build` writes the files for the website to `site/static/lang/`, with a list (`index.json`) that holds the SHA-256 of each file. It signs the list. The private key is not in this repository.
5. The files are served from https://konkomaji.com/geotagcamera/lang/.
6. In the app, **Settings > Appearance and language > Language** loads the list. A tap on a language downloads that one file. The app checks the signature of the list and the SHA-256 of the file, and refuses a file that does not match. Code: [`LangStore.kt`](../../app/src/main/java/com/geotagcamera/geotagginglocationonphoto/i18n/LangStore.kt).
7. The file stays on the phone, so the language works without internet. After an app update, the app looks once for a newer file of that language.

The files are text only. They hold no program code, and the app never runs anything from them.

## What the app sends

Nothing, as long as you use English and do not open the Language page. When the list or a file is loaded, the website sees the IP address and which file was asked for. See [PRIVACY.md](../../PRIVACY.md).

## F-Droid

F-Droid forbids downloading *executable* files without consent. These files are data, and the user starts the download. The download comes from one fixed server, so it belongs to the "Tethered Network Services" note that F-Droid already shows for this app.

## Correct a text or add a language

- **Correct a text:** change it in `<code>.json` here and open a pull request, or write to us in the app under Settings > Help and reports.
- **Add a language:** copy the structure of an existing file, add its plural forms to `PLURALS` in `site/tools/lang.py`, and run `check`.
- Translate the meaning, not word by word. Keep an English term where people who use phones and cameras in your language really say it.
- Keep every `{0}` and `{1}`, the word `DELETE`, and the product names.

The translations were made with the help of AI and have not been read by native speakers yet. Corrections are very welcome. They have the same licence as the app, GPL-3.0-or-later. The legal pages stay in English.
