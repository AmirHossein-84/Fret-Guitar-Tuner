# Fret on Android

Energy 2 / Rhythm 2 / Motion 1. The player should be able to identify the string and see which way to turn its peg while holding the guitar.

## Reference measurements

Both supplied portraits are 1080 × 2298 pixels. The instrument ends around y=2095, where the bottom navigation begins. Coordinates describe the source images, not fixed Android layout units.

| Detail | Acoustic | Electric |
|---|---|---|
| Crown | y=975 | y=943 |
| Visible instrument width including keys | about 666 px | about 460 px |
| Standard string order, top to bottom | D A E left, G B E right | E B G D A E left |
| Note circles | about 135 px across | about 135 px across |

Graphite uses the sampled background #1B1C1E, pad #2E2F34 and navigation #202125. The sampled switch green #00D295 is lifted to #27DEAE for small active labels. The black option keeps the same controls for dim rooms.

## Implementation

* The transparent sheet in `app/src/main/res/drawable-nodpi/headstocks.png` contains two original renders generated from the references. Draw a single half at its original aspect ratio. Keep all note labels and touch targets native so alternate tunings and left-handed playing work.
* On tall phones the two reference-tone controls flank the neck. Short screens and larger font scales move them underneath so they cannot obscure the strings. The central column has a 600 dp limit to keep tablets readable.
* The arc and grid show cents relative to the center pitch. Motion tracks pitch and beat changes. A check mark records a completed string.
* Space Grotesk separates the note from its octave. Inter keeps instructions readable. Tabular JetBrains Mono holds numeric readings steady.
* The library uses continuous pitch sequences for comparison. Panels group related settings. The metronome gives the largest type to tempo and splits the time signatures on narrow phones.
* Fret keeps its own name, tuning meter and navigation. The references supply the instrument proportions and material finishes.
