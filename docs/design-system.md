System: awn (own system; structure from the design-system skill, direction "Colour chapters" from tasteskill, seed 1409703933)

# Awn design system

Awn has one main screen, the Quran screen: the printed Mushaf page, floor to ceiling, with bars that float over it only when the user taps. Every other screen is a plain list on the page colour. The look rests on one rule: one accent, one kind of row, and nothing on a screen that its task does not need. `docs/redesign.md` is the behaviour spec for the screens below; `docs/copy.md` holds the vocabulary and copy rules.

## Type

- One Latin and Bangla UI face: Roundo (rounded geometric sans), weights 400 and 600. Bangla falls back to Noto Serif Bengali. Quran text uses the QPC Hafs font (mockups stand in Amiri Quran).
- Six sizes only, in sp: 12 (caption, word-by-word meanings), 14 (small), 16 (body), 22 (lead), 32 (title), 56 (poster). Quran text 26sp with line height 2.0 so a 15-line page fits the screen; page view may scale it by the user's zoom only.
- Poster and title: weight 600, tracking -0.025em, leading 1.05. Body: weight 400, leading 1.5. Sentence case everywhere; no uppercase tracking, no italics.
- Headlines two lines or fewer at every width. Running text is in the full ink of the mode. Second lines, references, numbers and hints are muted: the same ink at 72 %, still above 4.5:1 (`mutedContent`).

## Space

- 8dp grid. Tokens: 8, 16, 24, 32, 48, 64. Screen margin 16dp. Section gaps inside a screen 32dp.
- Touch targets 48dp minimum. Buttons 48dp tall, full width or content width, square corners.
- Safe areas respected; controls never sit under the navigation bar or the keyboard.

## Controls

- Bars and menus use icon buttons (48dp target, 24dp Material Symbols glyph) with a spoken label that says what pressing them does. Text buttons only where an icon would be ambiguous: dialog actions and the one primary action of a settings page.
- Buttons are flat fills with 14dp corners (soft rectangles, never pills): green fill with paper text on light modes, ochre fill with ink text on dark modes. One primary action per screen. A secondary action beside it (Listen, Recite) is a soft fill with an icon and its name.
- The audio bar is full width at the bottom of the Quran screen, in the page colour with a hairline on top. Idle: play, the reciter, Recite. Playing: the ayah with the reciter under it, previous, pause, next, close. The name carries a small arrow and opens the play options sheet, which holds the reciter, the range, the repeats, the pause, the sleep timer and the speed as names with values, then Play. The recite bar replaces the audio bar while reciting.
- Ayah selection opens the ayah sheet (`AyahSheet`): the reference, the enabled translations, and the actions as buttons with an icon and a name (play, recite, bookmark, copy, share). It takes at most 60 % of the height, leaves the page usable, and the page moves up so the ayah stays visible.
- Fills behind Quran text, never on the text: selected ayah (ochre), playing ayah (green, the ink on dark modes), playing word (ochre, on the ayah fill), bookmarked ayah (faint ochre). Fills cover each line fragment, so a long ayah has a stepped shape.
- Word states while reciting: confirmed, tentative, wrong, hidden. Light modes: green, ochre, red ink and a block for hidden words; dark modes: the light variants and a paper-coloured block.
- The word under review in the recite card: a selected-ayah fill behind the word and a 2dp ring in the accent; the ink keeps its colour. The review card is a non-modal floating card above the recite bar, at most 40 % of the screen high.
- Switches (`AwnSwitch`) are thin-rail: a 32dp wide, 4dp rail (ink at 25 % off, accent at 45 % on) and a 16dp round knob (off: page colour with a 2dp ring of the ink at 55 %; on: accent fill) that slides in 120 ms, inside a 48dp touch target; a settings row toggles from the whole row. Sliders: 8dp track in the ink at 30 % and a 24dp thumb in the accent.
- Single choices (`AwnChoiceRow`): the row shows the label, an optional hint line and the chosen value in the accent; a tap opens a menu anchored under the value (12dp corners, raised surface, 44dp items, tick on the chosen one). No segmented buttons, no chips, no rows that cycle on tap. Several choices at once are tick boxes.
- Steppers (`SettingsStepperRow`): minus, value in tabular figures, plus; each button is a 48dp touch target.
- Lists use one row (`AwnListRow`: name, muted detail under it, muted number or size at the end) and one quiet band (`AwnListBand`) between groups. No icons, arrows, badges, tiles or cards in lists.
- Tabs (`AwnTabRow`, `AwnScrollingTabRow` when the names do not fit) choose between lists or filter one: muted names, the chosen one in the accent with a 2dp line.
- A hairline (`hairlineTop`, `hairlineBottom`: 1dp, ink at 12 %) separates a bar from a page of the same colour, one ayah from the next in the line-by-line view, and the parts of a sheet. No other dividers, no outlined boxes, no shadows at rest, no gradients.
- Bars fade in and out in at most 120 ms; closing a popup, panel or selection is instant. Screens change with a 200 ms slide (150 to 250 ms is allowed): the new screen slides in from the trailing edge, Back slides the old one out to it and the previous screen in from the leading edge, mirrored in right-to-left layouts (`ScreenTransitions`, NavTransitionsTest). The manifest opts out of predictive back, whose back-to-home animation shrinks the whole window.

## Colour

Four colour modes, chosen in Settings > Colours as day colours (Awn, named Cream, or Light, named White) and night colours (Dark or Black), switched with the four swatches in the reader's More sheet or by following the phone theme. Bars have the page colour; sheets have a tone of their own.

| Mode | Page and bars | Sheets | Ink | Accent |
|---|---|---|---|---|
| Awn | paper #F4ECDA | #FBF7EC | ink #17160F | green #0E5A3C |
| Light | #FFFFFF | #FFFFFF | #1B1B1B | green |
| Dark | #121212 | #1F1F1F | #E8E2D2 | ochre |
| Black | #000000 | #171717 | #E8E2D2 | ochre |

Red #B5341F marks wrong words on light modes; #7CE29A, #F2C94C and #FF7A66 are the confirmed, tentative and wrong inks on dark modes. Learn keeps its ochre field in Awn mode. Status-bar and navigation-bar icons follow the colour actually painted under them, dark on light modes.

## Layout of the Quran screen

The page pager fills the screen; swiping right goes to the next page. Mushaf view: the printed page in the chosen print, header (surah that starts on the page, else the continuing one, at the left; juz and hizb quarter at the right), page number at the outer bottom corner; pages 1 and 2 as a centred block. Translation and Word by word views: one block per ayah under a surah band and the Basmalah. Top bar, when shown: back, two-line title (surah; page and juz), bookmark, view, More. The More sheet holds what changes the page (the four colour swatches, a text-size slider per visible layer, the layer switches in the line-by-line view, Show my words), then the links: Go to page, Search, Words on this page, Rotate, Settings.

## First-launch flow

A new installation shows the language screen once, then the Quran; the first Quran screen shows one welcome card, dimmed page behind it: "Choose your Mushaf" with the four editions as single-select rows (thumbnail, name, detail line, size; Indo-Pak preselected on a Bangla phone, Madinah 1421 otherwise), one ticked row for the app language's translation with word meanings, the line "Until then the page shows plain Arabic text", Download with the total size, Not now; then one progress bar with Keep reading and Cancel. The notice ("Learn with a teacher") appears before the first Learn open and, as a floating card, before the first recite from any entry (ayah menu, Hifz bar, Duas, voice search excepted); one flag covers both. Floating cards (print offer, Go to page) are `raisedSurface` with 14dp corners and a shadow, with soft-filled fields and flat 48dp buttons. An installation that already accepted the notice goes straight to the Quran. The language screen fills the window with binding green in Awn and Light and with the night page colour in Dark and Black, with the app mark (64dp), the title (22sp lead), two language blocks of at least 72dp (each language in its own script at 22sp with its name in the screen's language beneath, a 24dp ring that becomes a tick on the chosen one), and an ochre Continue button. The block chosen first is Bangla on a Bangla phone, else English; choosing a block rewrites the screen's own text at once, and Continue applies the language to the whole app. The Settings hub's Language row, first in the App group, opens the same choice in a dialog.

## Layout of the tab bar

Three destinations, Quran, Learn and Hifz, in a 64dp bar in the page colour with a hairline on top, under the tabs only; the Quran screen opens above the tabs without it and Back returns to the tab. Each destination is an icon (24dp) over a 12sp label and is at least 48dp wide and tall; the active one is in the accent, the others are muted. The Hifz icon is Material Symbols `psychology` (a head with a gear: mind and memory); the crossed-out eye reads as hidden and a heart as favourites. Each tab keeps its scroll position while another tab shows; Back on Learn or Hifz goes to Quran, Back on Quran leaves the app. A fresh start opens Quran.

## Layout of the Quran tab

Top bar: the title, search, settings; a book button joins them once the continue block has scrolled away. Body, one scrolling list: the continue block (where the user stopped, one tap opens the page), then four tabs that stay on top while the list scrolls: Surahs, Juz, Topics (with Duas first) and Saved (bookmarks and recent pages). A surah row is its number, its name and its page; the meaning is off until the user turns it on in Settings, Quran page. Bands divide the surah list by juz with the first page at the end. A handle at the right edge drags through the list. Page numbers follow the print chosen in Settings (IndoPak has no page table yet and uses the 1421 print). Search takes a page number or an ayah reference as well as text, and holds the way to find an ayah by reciting it.

## Layout of the Duas screens

The collection: title and search in the top bar, the filters as tabs, the ten starters, then one row per group with its number of duas at the end and the learned ones under the name. One dua has the whole screen: the Arabic, the translation, the reference, the links. Listen and Recite sit side by side under it; a tap opens that control above them and a second tap closes it, and Listen starts playing at once.

## Layout of the Settings screen

The hub is names and current values only: a search button in the top bar, then small accent headings: Reading (Quran page, Audio, Colours), Practice (Recite and Hifz, Learn), App (Language, Downloads, Backup, About). Each row is the name with its value as a muted second line; no icons, no arrows. Searching filters every setting of every page (label and value names, English and Bangla); a result opens its page scrolled to the row, which flashes once.
Inner pages use the same two-line rows under small accent group headings: switches (`SettingsSwitchRow`), choices, steppers, links (`SettingsLinkRow`). Text sizes are not here: they are set in the reader, where the result shows. Downloads opens with the total on the phone, then one row per kind with its size at the end.
Downloadable lists (translations, transliteration, word by word, single-word audio, lesson sounds) are one page each, opened from a row; the four Mushaf editions have one chooser screen (preview pager, Download, Use, Delete) reached from Quran page and Downloads. Entries sit under a heading in the language's own script with its name in the app language at the end; each row has a tick box at the start (only once the entry is on the phone), the name with a muted detail line (size, progress; Included for an entry that ships in the app, of which there are none now), and one button at the end: download, cancel, or remove (not for bundled entries). Remove asks first in a small dialog that names the entry and the space it frees.

## Layout of the Learn screen

Ochre field in Awn mode. Two figure tiles (days in a row, pages this week), the revise action with its count, the lessons, and the day's snippet with its reference.

## Gates

- Compose gate test: no `.dp` literal outside the theme package except 0, 1, 2, 4; no `.sp` literal; no `Color(0x` literal; sizes come from `Spacing.kt`, `Type.kt`, `Color.kt`.
- Copy gate: no quoted text in a Compose text call; banned words in any string file are listed in `docs/copy.md` rule 9.
- Navigation gate: every `NavHost` passes the four `ScreenTransitions` (a slide of 150 to 250 ms) and the manifest sets `enableOnBackInvokedCallback="false"`.
- Screenshot check on the phone at font scale 1.0 and 1.3, in Awn and Black mode, for every screen above (no emulator is used).
