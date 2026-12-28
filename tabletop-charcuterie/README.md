# Tabletop Charcuterie website

Static site with no build step or external libraries.

Three layouts share the same content, `style.css`, `script.js` and `assets/`:

- `index.html`: Layout A, platter
- `option-b.html`: Layout B, full-width photo with one product per row
- `option-c.html`: Layout C, printed menu with side headings

To choose B or C, rename it to `index.html` and delete its `<meta name="robots" content="noindex">` line. Then delete the layouts you don't use.

- **Preview:** run `python3 -m http.server` in this folder and open http://localhost:8000
- **Publish:** copy the contents of this folder to the root of the repository that serves tabletopcharcuterie.com. Keep that repository's `CNAME` file.
- **Change prices or text:** edit every layout you're keeping, and replace `assets/tt_full_menu.pdf` so the two agree.
- **Colours:** set at the top of `style.css`.
- **Photos:** each one has a 600px and a 1200px WebP version in `assets/img`.
