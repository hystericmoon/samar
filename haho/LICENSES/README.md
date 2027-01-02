# Font licences

Each font bundled in `src/main/res/font/` is licensed under the SIL Open Font License 1.1:

- `mona_sans_variable.ttf` — `ofl_mona_sans.txt`
- `inter_variable.ttf` — `ofl_inter.txt`
- `jetbrains_mono_variable.ttf` — `ofl_jetbrains_mono.txt`

Android's AAPT2 resource compiler forbids `.txt` files directly inside `res/font/`, so the licence texts ship here in `LICENSES/` and in `src/main/res/raw/` for in-app licence readers.
