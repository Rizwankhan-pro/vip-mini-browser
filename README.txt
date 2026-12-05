VIP MINI BROWSER - starter project

This is a starter Android WebView browser project intended to be built by GitHub Actions.
It is NOT yet a production-ready release.

WHAT WORKS IN THIS STARTER
- Opens normal HTTP/HTTPS websites inside the app.
- Back, forward, reload and address bar.
- Bookmark list UI.
- Continue Bookmark button asks the user before running a selected bookmarklet.
- Basic admin UI placeholder.

IMPORTANT LIMITATIONS
- The admin page currently adds bookmarks on this device only.
- Shared bookmark reading is a placeholder using Firebase Realtime Database REST.
- Secure shared add/edit/delete needs a Firebase project and server-side authentication/rules.
- Do not publish an admin PIN or privileged database secret inside the APK.
- Bookmarklets can access/modify the open page. Only run code you trust.
- Some websites block scripts or restrict embedded browser usage.
- This starter has no multi-tab UI yet.

BUILD WITH GITHUB
1. Create a new GitHub repository.
2. Upload/extract all files from this ZIP into the repository root.
3. Open Actions tab and run "Build VIP Mini Browser APK".
4. When complete, open the workflow run and download artifact "VIP-MINI-BROWSER-APK".
5. The APK is inside the downloaded artifact ZIP.

NEXT SETUP REQUIRED
Before shared admin management is enabled, configure Firebase Realtime Database and secure admin authentication/rules.
Do not use public write access for the database. Do not put service-account credentials in the app.
