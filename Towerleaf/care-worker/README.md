# Optional AI care notes

You can skip this folder and use all 18 offline profiles, multilingual search, online plant verification, photos, the calculator and saved cards. Generative care notes require a separate service. The APK ships without a configured service or credentials.

## Set up a personal Worker

This example uses a Cloudflare account, Workers AI and a current Node.js installation. Check your [usage limits and pricing](https://developers.cloudflare.com/workers-ai/platform/pricing/) first. Deploying creates a public HTTPS endpoint that requires your private access code. For a public app, replace the shared code with per-user authentication and apply usage limits.

From the TowerleafAndroid directory, run the following in PowerShell. The test command uses simulated responses. The deploy command publishes the Worker to your own account.

```powershell
cd care-worker
node --test test.mjs
npx wrangler@latest login
npx wrangler@latest deploy
npx wrangler@latest secret put APP_TOKEN
```

1. When prompted for APP_TOKEN, enter a new random 32-character alphanumeric code from your password manager. Keep the code private. The service rejects requests until you set it.
2. In **Plant → AI care**, enter your deployed Worker URL from the deploy command and the same access code. Keep provider credentials out of the app and Git.
3. Tap **Enable**. Try the exact scientific name of a species outside the starter set, such as **Mangifera indica**. A single new species match can receive notes. A genus, an ambiguous match, a local profile or a previously saved record will not trigger generation. If needed, use a more specific name.
4. Review the **AI estimate** before saving. The mobile app rejects mismatched identities and numeric water or fertiliser instructions. Always use measured volumes and label instructions for amounts. The AI may still be wrong.
5. Tap **AI on → Disconnect** to stop future requests. The code is held in activity memory. Rotation or closing the app can require reconnection. Use the Cloudflare dashboard to disable or remove an unused deployment.

## How the request works

The app posts a botanical name and taxon ID over HTTPS. The Worker authenticates the request, checks the active taxon with iNaturalist and sends only the verified name to a Workers AI model. It validates the returned fields before responding. If authentication, verification or generation fails, the plant can still be saved with manual notes.

See [Workers AI JSON mode](https://developers.cloudflare.com/workers-ai/features/json-mode/), [Worker configuration](https://developers.cloudflare.com/workers/wrangler/configuration/) and [secret management](https://developers.cloudflare.com/workers/wrangler/commands/workers/). The packaged service was tested with fixtures. A live deployment and account-specific billing were not tested.

