# مستعملك Web — first launch setup

The website is published with GitHub Pages from this folder.

After the first successful Pages deployment:
1. Add the published host (for example `malkmasr0-dot.github.io`) to Firebase Authentication > Settings > Authorized domains.
2. Confirm Google is enabled under Firebase Authentication > Sign-in method.
3. Register a Firebase Web App in Project settings and replace the appId in `app.js` with the Web App ID if the current Android app ID is not accepted by Firebase Web SDK.
4. Test Google sign-in, listing browse, and listing creation with a normal user account.

The website uses the existing Firestore `listings` collection and the same Firebase project as the Android app. The website client must use a registered Firebase Web App ID (Project settings → Your apps → Add app → Web); do not use the Android app ID in the web configuration.


## Public listing browse

The website lets signed-out visitors browse only listings whose `status` is `AVAILABLE`.
The matching rule is in the repository root `firestore.rules`; publishing website files to GitHub Pages does **not** publish Firestore rules.

To activate public browsing in the live Firebase project:
1. Open Firebase Console → Firestore Database → Rules.
2. In the existing `match /listings/{listingId}` block, replace only the `allow get` and `allow list` rules with the public-read rules from the repository's `firestore.rules`. The current launch-location helper accepts both Malawy and Dairut; publish the updated rules to allow Dairut listings while keeping all other validations unchanged.
3. Keep `allow create`, `allow update`, and `allow delete` unchanged.
4. Publish the rules, then open the website in a private/incognito browser window to test signed-out browsing.

Do not replace the whole Firestore ruleset with a permissive rule. The rest of the collections must remain protected.
