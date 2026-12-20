# Liquid Glass attribution

Kimo's Liquid Glass engine (`extensions/instagram/.../patches/navigation/liquidglass/`, `GlassNavigationBar.java`,
`BottomSheetImeAdjuster.java`, and the matching hooks in `LiquidGlassNavBarPatch.kt`) is carried over from **Melo**,
which ported it from southstar21's patches and adapted Kyant's AndroidLiquidGlass shaders.

Add these lines to the repository's `NOTICE` (the source headers point at it, and this archive did not include one):

```
Liquid Glass navigation bar, header blur, Reels frosted strip & glass sheets
  (southstar21dev/southstar21-patches): southstar21
  https://github.com/southstar21dev/southstar21-patches
AndroidLiquidGlass shader/lens adaptation (Kyant0/AndroidLiquidGlass, Copyright 2025 Kyant, Apache-2.0,
  see LICENSES/AndroidLiquidGlass-Apache-2.0.txt): Kyant
  https://github.com/Kyant0/AndroidLiquidGlass
Carried over from Melo (GPLv3, derived from crimera/piko): the Liquid Glass engine and its settings.
```

`LICENSES/AndroidLiquidGlass-Apache-2.0.txt` is the Apache-2.0 text those headers refer to.
