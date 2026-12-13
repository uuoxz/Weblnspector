# WebInspector public plugin catalogue

A static, self-hostable catalogue. Nothing is published automatically. Generate the index with `python plugin-store/generate-index.py OWNER/REPOSITORY --ref main` in your repository, review the scripts, commit the `plugin-store` folder, then publish the repository as public. In WebInspector's Plugin Studio enter `https://raw.githubusercontent.com/OWNER/REPOSITORY/main/plugin-store/index.json`. No external server is needed. The SHA-256 hashes verify bytes, not author identity. Changes are review-only; scheduling is not granted by the catalogue.

The catalog now supports category metadata and seven scripts. `site-preview/` is a local static preview. To publish, enable GitHub Pages using GitHub Actions and trigger the `Publish Plugin Store` workflow, which generates source URLs pinned to the current commit. Do not use the local preview as proof of publication.
