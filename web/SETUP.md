# مستعملك Web — first launch setup

The website is published with GitHub Pages from this folder.

After the first successful Pages deployment:
1. Add the published host (for example `malkmasr0-dot.github.io`) to Firebase Authentication > Settings > Authorized domains.
2. Confirm Google is enabled under Firebase Authentication > Sign-in method.
3. Register a Firebase Web App in Project settings and replace the appId in `app.js` with the Web App ID if the current Android app ID is not accepted by Firebase Web SDK.
4. Test Google sign-in, listing browse, and listing creation with a normal user account.

The website uses the existing Firestore `listings` collection and its current security rules. It does not change Android app code or security rules.
