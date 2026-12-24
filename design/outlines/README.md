# Pose outlines

These pages make the 3D outlines (`o_*.webp`) from the example photos. The app does not contain the models.

1. Copy this folder to a temporary folder. Add the folders `in`, `raw` and `out`. Put the photos in `in`.
2. Run `serve.ps1 infer.html 270`. It measures the depth and finds the person.
3. Run `serve.ps1 draw.html 100`. It draws the outlines in `out`.
4. Copy each outline to `drawable-nodpi` as `o_<pose>.webp`.

The photo names are at the top of each page.
