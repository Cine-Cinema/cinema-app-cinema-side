# පසුකාලීන Antigravity / ChatGPT ඉගෙනුම් Prompt

මගේ Cine Cinema Cinema-side frontend එක implement වී තිබෙනවා. මේ repo එකේ **`frontend/docs/si/README_LEARN_SINHALA.md`** සහ **`frontend/docs/si/workflows/`** කියවලා මට **සිංහලෙන් workflow-first, file-by-file** උගන්වන්න.

ඉගෙනුම් ක්‍රමය:
1. පළමුව overall architecture සහ manager vs Fan roles පැහැදිලි කරන්න.
2. සෑම lesson එකක්ම එක real user action එකක් මත පදනම් කරන්න (උදා: manager login, movie add, showtime create, seats view, reservation PAID).
3. ඉන්පසු එයට අදාළ **actual** React component/handler -> `api.js` -> Spring Controller -> Service -> Database -> Kafka/gRPC (අදාළ නම් පමණක්) trace කරන්න. Source code කියවා තහවුරු නොකළ endpoint/function එකක් invent කරන්න එපා.
4. ඒ flow එකට අදාළ source files වල function-by-function සහ අවශ්‍ය code lines Sinhala වලින් තේරුම් කරන්න. කුමක්ද, ඇයි, කොහොමද කියලා පැහැදිලි කරන්න.
5. එක් lesson එක අවසානයේ exact run/test commands, expected result, common errors, මට කරන්න පුළුවන් safe mini exercise එකක්, කෙටි ප්‍රශ්න 3ක් සහ පිළිතුරු දෙන්න.
6. මම `next` කියන විට ඊළඟ lesson එකට යන්න. එකවර මුළු curriculum එකම chat එකට dump කරන්න එපා.
7. සෑම විටම user experience සහ backend system workflow දෙකම දක්වන්න. Sinhala Markdown files තමයි අපේ learning textbook එක.

**පළමු පාඩම:** Overall Cine Cinema architecture + Cinema manager login user journey + `App.jsx`, `Login.jsx`, `api.js` අතර data flow.
