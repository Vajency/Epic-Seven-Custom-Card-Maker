**get it from the website, its easier:** https://itugacha.github.io/card-maker/ (one click download, no github account needed, always the newest version)download, no github account needed, always the newest version)

# itu's card bot (shapes only, v0.1)

Draws a profile card.json in Epic Seven on Android. Text layers are skipped for now.

## Use
1. Turn on accessibility (Android 13+: allow restricted settings first).
2. Import a card (`test-card.json` is a 4-layer one).
3. START THE CAT, open a **blank** card on the shapes tab, press **TEST 1**.
4. The test layer is a black square covering the whole card. Then START draws the rest.
   While drawing, the cat in the bottom left is STOP. After a stop, undo the unfinished layer, then START resumes.

Positions are built in for a 2340x1080-shaped screen. On other phones use opts > CALIBRATE with the colour view open.

## If something lands wrong
- Shape is off to one side after resizing: untick "arrows grow both sides" and try again on a blank card.
- Taps missed: tick "slow phone mode".

## Credits
Cat art, look and gesture approach from itu's bot (MIT, see LICENSE).
card.json format, shape start sizes: E7gear/e7-profilecard (none of its code or images are included).
Unofficial. Automating the game may break its rules; use at your own risk.
