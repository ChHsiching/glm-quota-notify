# Copy of the Compose tables of design-tokens.md

Copied verbatim on 2026-12-03 from the research notes document
design-tokens.md (section 10, Proposal for Compose: the tables
GqnColors, GqnType and GqnDimens). The theme tests assert the
'app's ui.theme objects against this copy; that document is the source
of truth, and its values themselves come from the prototype's style
sheets as the document records line by line.


### `GqnColors` (name, light, dark)

| Name | Light | Dark |
|---|---|---|
| page | `#F8F8F8` | `#161616` |
| card | `#FFFFFF` | `#2B2B2B` |
| sheet | `#FFFFFF` | `#2B2B2B` |
| textPrimary | `#171717` | `#F5F5F5` |
| textSecondary | `#5A5A5A` | `#B3B3B3` |
| textTertiary | `#9E9E9E` | `#666666` |
| textSoft | `#595959` | `#B3B3B3` |
| line | `#0D0D0D` at 10 % | `#FFFFFF` at 10 % |
| lineFocus | `#0D0D0D` at 15 % | `#FFFFFF` at 15 % |
| rowRule | `#0D0D0D` at 7 % | `#FFFFFF` at 7 % |
| cardEdge | `#0D0D0D` at 8 % | transparent |
| fill | `#0D0D0D` at 3 % | `#FFFFFF` at 5 % |
| fillTile | `#0D0D0D` at 2.1 % | `#FFFFFF` at 3.5 % |
| fillHover | `#0D0D0D` at 5 % | `#FFFFFF` at 10 % |
| pressTint | `#0D0D0D` at 5 % | `#FFFFFF` at 5 % |
| selectedFill | `#0D0D0D` at 5 % | `#FFFFFF` at 10 % |
| menuPress | `#F0F0F0` | `#363636` |
| buttonSecondary | `#E6E6E6` | `#363636` |
| switchOff | `#000000` at 30 % | `#FFFFFF` at 30 % |
| series1 | `#0B7FFF` | `#4099FF` |
| series2 | `#1E8A3E` | `#46BF72` |
| series3 | `#9E77ED` | `#7B5CE5` |
| series4 | `#E07B00` | `#FF8A30` |
| seriesDim | `#ADADAD` | `#747474` |
| heat1 | series1 at 18 % over page | series1 at 24 % over page |
| heat2 | series1 at 36 % over page | series1 at 42 % over page |
| heat3 | series1 at 58 % over page | series1 at 62 % over page |
| heat4 | `#0066DD` | `#80BEFF` |
| warning | `#E07B00` | `#FF8A30` |
| warningText | `#914E00` | `#FFA159` |
| warningWash | `#E07B00` at 12 % | `#FF8A30` at 16 % |
| danger | `#E03131` | `#FF5C5C` |
| dangerText | `#B42020` | `#FF8585` |
| onDanger | `#FFFFFF` | `#FFFFFF` |
| dangerWash | `#E03131` at 12 % (the chart's bad zone; the remove action presses at 10 %, Z 468) | `#FF5C5C` at 12 % |
| success | `#1D863B` | `#46BF72` |
| onSuccess | `#FFFFFF` | `#000000` |
| successWash | `#EAF7EE` | `#46BF72` at 16 % |
| successText | `#166B32` | `#87D9A4` |
| primary | `#000000` | `#FFFFFF` |
| onPrimary | `#FFFFFF` | `#000000` |
| handle | `#9E9E9E` | `#5E5E5E` |
| scrim | `#000000` at 45 % | `#000000` at 64 % |
| toastBg | `#FFFFFF` at 60 % | `#2B2B2B` at 60 % |


### `GqnType` (name, size in sp at 100 %, line height, weight, role)

| Name | Size (sp) | Line height | Weight | Role |
|---|---|---|---|---|
| micro | 12 | 1.5 | 500 | plan pill, tile size caption, KPI sub, chart axes, menu key line |
| label | 13 | 1.5 | 400 | select value, gift pill (500), reset-row sub, legend, readout, hints, captions |
| labelTight | 13 | 1.375 | 400 | menu items |
| body | 14 | 1.5 | 400–500 | rows, values, state word (500), headings of 16, settings labels (500), KPI label |
| bodyRelaxed | 14 | 1.625 | 400 | buttons, tile text, notices, captions, intro, foot |
| bodyLoose | 14 | 1.714 | 400 | confirmation paragraph |
| heading | 16 | 1.5 | 500–600 | state word, section and sheet titles, stats figures |
| figure | 18 | 1.5 | 600 | tile figure, KPI value, waste figure (tracking −0.01em on the KPI) |
| display | 24 | 1.3333 | 600 | page title (tracking −0.025em) |
| chartText | 12·ts units | 1 | 400 | SVG chart text, secondary colour |


### `GqnDimens` (name, dp)

| Name | dp |
|---|---|
| screenWidth | 400 |
| screenHeight | 869 |
| statusBar | 48 |
| pagePaddingH | 16 |
| pagePaddingBottom | 24 (× spacing factor; 36 at ts=2) |
| topbarMinHeight | 44 (× spacing factor) |
| topbarPaddingH | 8 |
| iconButton | 24 |
| iconButtonTarget | −10 inset (44 box) |
| selectHeight | 32 (× spacing factor) |
| selectPadding | 10 left, 8 right |
| selectTarget | −6 vertical inset |
| segTrackPadding | 2 |
| segButtonHeight | 28 (× spacing factor) |
| segButtonPaddingH | 12 |
| segTarget | −8 vertical inset |
| switchWidth | 32 (fixed) |
| switchHeight | 18 (fixed) |
| switchThumb | 16 |
| switchTravel | 14 |
| switchTarget | −8 vertical, −12 horizontal inset |
| buttonHeight | 44 (× spacing factor) |
| buttonPaddingH | 16 |
| buttonSmallHeight | 28 (× spacing factor) |
| buttonSmallPaddingH | 10 |
| buttonGhostHeight | 32 (× spacing factor) |
| buttonSmallTarget | −8 vertical, −4 horizontal inset |
| fieldHeight | 40 (fixed) |
| fieldPaddingH | 12 |
| fieldRadius | 8 |
| pasteButtonHeight | 28 (× spacing factor) |
| settingsRowMinHeight | 48 (× spacing factor) |
| settingsRowPaddingH | 16 |
| settingsRowPaddingV | 8 (× spacing factor) |
| kvRowMinHeight | 44 (× spacing factor) |
| listItemMinHeight | 44 (× spacing factor) |
| listItemPaddingH | 12 |
| pillMinHeight | 20 (× ts) |
| giftPillMinHeight | 24 (× ts) |
| pillPaddingH | 8 |
| pillTarget | −10 vertical, −8 horizontal inset |
| noticePadding | 10 vertical, 14 horizontal |
| bannerPadding | 6, 12 leading |
| menuPadding | 4 |
| menuItemMinHeight | 28 (× spacing factor) |
| menuItemTarget | −8 vertical inset |
| menuWidth | min(236 × ts, 100% − 24) |
| toastBottom | max(24, 24 × ts) |
| toastPadding | 12 vertical, 16 horizontal |
| cardRadius | 12 |
| tileRadius | 12 |
| noticeRadius | 10 |
| overlayRadius | 16 (sheet top corners, dialog, toast) |
| buttonRadius | 8 |
| smallRadius | 6 (small button, select, paste, menu item, stepper, legend) |
| segmentRadius | 999 |
| grabberSize | 36 × 4 |
| meterHeight | 8 |
| meterRadius | 999 |
| barMaxWidth | 24 |
| trendHeight | 172 (+44 × (ts−1)) |
| curvePlotHeight | 100 (+20 × (ts−1)) viewBox units |
| hoursPlotHeight | 88 (+16 × (ts−1)) |
| peakBandWidth | 16.667 % of plot, at 58.333 % |
| heatCell | square, radius 3, gap 3 |
| targetMin | 44 (every control's reached target) |
| pressScale | 0.96 (list row 0.98) |
