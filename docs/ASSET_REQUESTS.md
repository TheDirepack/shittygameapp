# Optional image-generation requests

**No assets are required for the prototype.** It already uses procedural pixels, Compose shapes, and a generic palette. These prompts are only for a future reusable source pack that can be quantized by the `media` module. Do not generate per-level or per-game artwork.

## Generic silhouette source pack

Create **one image per subject**, with these shared requirements:

> Minimal flat vector silhouette of a [SUBJECT], solid pure black shape on a pure white background, centered with 15% empty padding on every side, bold closed shapes, large clearly separated regions, no fine detail, no texture, no gradient, no shadow, no outline effects, no text, no letters, no logo, no border, no background objects. Use a straight-on side or top view with an instantly recognizable outline. The image must remain readable when reduced to a 12-by-12-pixel grid and quantized to four colors. Square 1024x1024 canvas.

Use these twelve subjects:

1. five-point star
2. heart
3. simple five-petal flower
4. deciduous tree with a round canopy
5. fish
6. flying bird
7. sitting cat
8. butterfly
9. simple house with a triangular roof
10. passenger car
11. upright rocket
12. symmetric geometric diamond emblem

**Delivery:** twelve separate PNGs named `star.png`, `heart.png`, `flower.png`, `tree.png`, `fish.png`, `bird.png`, `cat.png`, `butterfly.png`, `house.png`, `car.png`, `rocket.png`, and `diamond.png`. White backgrounds are intentional; the media importer can treat them as empty space. Do not provide a contact sheet.

## Optional generic background tile

> Seamless tileable background pattern made only from a faint square pixel grid, thin uniform lines, dark neutral gray lines on a pure white background, no noise, no vignette, no gradients, no objects, no text, low visual contrast, suitable for placing behind a mobile puzzle board without competing with the puzzle colors. Exactly 16 equally spaced grid cells in each direction, square 512x512 canvas.

**Delivery:** `pixel-grid.png`. This is optional decoration, not a dependency.

## Acceptance check

Before delivery, reduce each silhouette to 16x16 pixels and confirm that the subject remains recognizable and that the result contains broad connected regions rather than scattered single-pixel noise. Generic, simple, and reusable is the goal; visual sophistication is not.
