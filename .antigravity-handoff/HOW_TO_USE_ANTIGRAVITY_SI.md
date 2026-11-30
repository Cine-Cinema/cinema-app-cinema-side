# Google Antigravity – Cine Cinema Frontend සම්පූර්ණ කිරීම

## ඔබ මේ ෆයිල් එක භාවිත කරන්නේ කොහොමද?

ඔබගේ terminal එක දැන් මේ directory එකේ තියෙනවා:

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
pwd
```

මෙතැනින්ම Antigravity open කරන්න. එහි **Gemini Hydrogen** model එක පෙන්වනවා නම් එය තෝරන්න. (ඔබ කියූ “Hydragon” කියන්නේ බොහෝ විට “Hydrogen” model එකයි.) Model එක වෙනස් වුණත් master prompt එකේ උපදෙස් වලංගුයි.

### ආරක්ෂිත ආරම්භයක්

```bash
git status --short
```

ඔබගේ වැඩ වෙනස් වී ඇතිනම් Antigravity agent එකට ඒවා මකා දමන්න හෝ overwrite කරන්න ඉඩ දෙන්න එපා. `frontend/` folder එකේ අමතර backup එකක් අවශ්‍ය නම් repository එකෙන් **පිටත** backup එකක් ගන්න:

```bash
cp -a frontend ../cinema-frontend-before-antigravity-backup
```

ඉන්පසු `ANTIGRAVITY_GEMINI_HYDROGEN_MASTER_PROMPT.md` file එක Antigravity agent chat එකට සම්පූර්ණයෙන් paste කරන්න. Agent එකට **මේ repo එක inspect කරන්න, code වෙනස් කරන්න, run/build/test කරන්න, ඒ code එකම පදනම් කරගෙන Sinhala Markdown files හදන්න** කියලා එහි පැහැදිලි උපදෙස් තියෙනවා.

> Prompt file එක project root එකට copy කරලා `@...` ලෙස refer කළ හැකිද කියන එක ඔබ භාවිත කරන Antigravity version එකේ file-attach පහසුකම් අනුව වෙනස් විය හැක. සැකයක් තියෙනවා නම් file content එක copy-paste කරන්න.

## සාධාරණව බලන්න ඕන ප්‍රධාන කාරණා

- Design එක **white/violet** තබා ගන්න.
- Mobile 320px සිට desktop දක්වා pages පරීක්ෂා කරන්න.
- Backend එකේ නැති API path එකක් **වැඩ කරනවා කියලා** නොපෙන්වන්න.
- Cinema frontend එකේ seat map එක **view-only**.
- Kafka සහ gRPC contract මාරු කරන්න එපා.
- Code comments ඉංග්‍රීසිවලින් පැහැදිලිව; ඉගෙනුම් Markdown files ස්වභාවික **සිංහලෙන්**.
- `frontend/docs/si/` තුළ source file අනුවත් overall workflow අනුවත් lessons ලියලා තියෙනවාද බලන්න.

## Antigravity අවසන් කළ පසු ඔබගේ check list

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
npm run build
```

Browser එකෙන් mobile mode (**Firefox: Ctrl+Shift+M**) භාවිත කර login, movies, posters, showtimes, seats, reservations, profile pages පරීක්ෂා කරන්න. Agent එකේ `PASS` කියන වචනයට පමණක් විශ්වාස නොකර build output, Browser Network requests සහ Spring Boot logs බලන්න.

## ඉගෙනීම ආරම්භ කිරීම

`frontend/docs/si/README_LEARN_SINHALA.md` කියවන්න. පළමුව **overall flow**, ඉන්පසු **user action -> React file -> backend API -> DB/Kafka result**, අවසානයේ **file-by-file code** පියවරෙන් පියවර ඉගෙන ගන්න.

සම්පූර්ණ code එක line-by-line එකවර මතක තබා ගැනීමට උත්සාහ නොකරන්න. වඩා හොඳ ක්‍රමය: **එක් user action එකක් තෝරන්න -> ඒ flow එක trace කරන්න -> පරීක්ෂා කරන්න -> කුඩා වෙනසක් කරලා නැවත test කරන්න.**
