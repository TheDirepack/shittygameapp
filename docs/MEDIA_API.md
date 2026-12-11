# Media quantization contract

Implement in `media/src/main/java/com/thedirepack/shittygameapp/media/` without editing the provided API data types or another module.

Required concrete class: `KMeansMediaQuantizer(seed: Long = 0)` implementing `MediaQuantizer`, with `id = "kmeans"`.

- Deterministic bounded k-means using the supplied seed; no platform/global random and no Android bitmap dependency.
- Treat alpha-zero pixels as transparent (`null`). All other pixels are opaque for quantization purposes; preserve their RGB color only.
- Require `colorCount > 0`; cap palette size at the number of opaque source pixels. A fully transparent image returns one transparent palette entry and only null pixels.
- Use bounded initialization and iteration counts, deterministic tie-breaking, and nearest RGB distance. Empty clusters need an explicit deterministic recovery policy.
- Return one-based `ColorId` values matching the returned palette. `QuantizedImage.toPixelGrid()` must preserve dimensions and transparency.
- Keep centroid initialization, distance, and update helpers in separate files when they are substantial.

Tests must cover solid images, transparency, fewer source pixels than requested colors, duplicate colors, empty clusters, bounded work, exact palette/index mapping, and at least 100 deterministic synthetic-image comparisons. Do not add a LevelGenerator adapter yet; shared ant-art level construction is being implemented separately.
