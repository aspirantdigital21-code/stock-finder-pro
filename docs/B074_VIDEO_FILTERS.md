# B074 — video color effects and filters

Baseline B073 13c28da3a8c47125cefd9c7d6a890720dfbf768a; Actions 47505337528 success. Version 0.74.0 / 74.

## Scope
Existing verified prepared local video inputs in URL creative editor > Filters. Six presets: Original (0/0/0), Mono (0/0/-100), Vivid (0/12/35), Soft (8/-15/-15), Cinema (-5/20/-25), Bright (15/5/10), expressed as brightness/contrast/saturation adjustments. Preset selection replaces settings; manual adjustment may create a custom combination. Brightness and contrast -50..50, saturation -100..100; integer values, explicit reset. Constant color effects only; no LUT, AI enhancement, temporal effects or additional transitions in this build.

LocalColorEffects builds Media3 1.5.1 Brightness, Contrast and HslAdjustment in that order after geometry. InlineEditPreview and renderMovie share the builder. Preview is lower resolution; rendered output preview uses no additional effect or speed adjustment. Same settings are baked into MP4 export with trim, sizing, rotation, mirror, compression and B070 constant speed where supported. Existing duration, geometry, audio presence and export validation remain; visual quality and exact A/V sync require device review. Source file unchanged. Credits record actual values. Audio extraction B073 stays separate from video filters. Existing Studio and Library default to neutral local filters. No new dependencies, permissions, signing, app ID or persistent project changes.

LocalFilterPolicyTest covers presets, neutral state and adjustment bounds. 36 mandatory suites, 120 manual scenarios NOT RUN. CI pending at commit. GPU/encoder and rendered colors not verified. B075 local format conversion remains next; do not claim general MKV/TS support yet.
