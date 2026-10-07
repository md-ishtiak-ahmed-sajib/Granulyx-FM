# Analysis algorithm

The geometric baseline is implemented; [Memory](MEMORY.md) distinguishes executed software checks from unmeasured physical accuracy. [Tasks](../TASKS.md) preserves outstanding release gates.

1. CameraX captures a high-resolution JPEG into private staging. Preserve EXIF orientation, native dimensions, camera/device identity, timestamp and source SHA-256.
2. Decode with bounded memory and normalize EXIF orientation. Processing-image dimensions remain explicit. No upsampling can satisfy resolution requirements.
3. Detect all four unique DICT_4X4_50 markers and refine corners to subpixel coordinates. Known 30 mm marker corners map to the versioned A4 board. Fit homographies and evaluate each marker held out from fitting. Require a physically verified printed reference, adequate native and processing resolution, bounded perspective and held-out error.
4. Map the 180 x 110 mm ROI into a rectified image at at most 10 processing pixels/mm. Save source/board/ROI transforms. A homography corrects the plane only; lens distortion and stone height remain limitations.
5. Check ROI contrast and Laplacian focus variance. Report saturation warnings. These provisional gates need diffuse-light, blur and glare fixtures before field thresholds can be established.
6. Apply CLAHE, background-dependent Otsu threshold and morphological opening. Connected components and distance-transform seeds feed watershed separation. Sparse/dense foreground checks reject unusable scenes.
7. Extract contours and hulls, area, perimeter, rotated axes, minimum/maximum Feret dimensions, circularity, solidity and aspect ratio. Record clipped, too-small, unsupported-size or unresolved concave contours. Excess clipped/unresolved area rejects analysis.
8. Convert lengths using pixels/mm and areas using its square. Minimum Feret is a transparent sieve-size proxy. Only approximately 4.75-20 mm proxy sizes are represented by this first release.
9. Estimate mass in kilograms as `area_mm² × minor_axis_mm × thickness_coefficient × density_kg/m³ / 1e9`. Assign retaining intervals with exact equality on the retaining sieve; include top overflow and explicit pan.
10. Calculate mass-normalized retained and cumulative percentages only over represented particles. Coverage is `VISIBLE_COARSE_ONLY`; unobservable pan is unknown, never zero. Report the photographed visible coarse specimen scope and exclusions. No whole-bulk-sample inference is made.
11. The pure Kotlin FM calculator requires a configured summation series and complete supported distribution. Default coarse flags are disabled; coarse image results therefore explain FM unavailability.
12. Save overlays, result metadata and all assumptions. No fixed confidence probability is generated. Quality evidence and uncalibrated geometric-estimate status remain visible.

Each stage checks coroutine cancellation; native images and buffers close on success, failure and cancellation. Debug accepted-mask output is opt-in. Count, area and volume fractions are diagnostic predictors only. `RegressionPredictor` validates future artifacts separately from per-particle geometric mass estimation; no reviewed artifact is currently deployed.
