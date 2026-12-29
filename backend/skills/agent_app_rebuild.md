# Agent App Rebuild

## Research before building

- Inventory the original app before writing code. List its screens, flows, agent components, connectors, memory, permissions, schedules, files, avatar, and settings, then mark each item as must have, should have, or not rebuilt because it belongs to the original service, such as its cloud login, payment, or proprietary model.

- Inventory from the user's own screenshots when they send them. Every visible tab, menu, segmented control, sort option, and file source in the screenshot enters the parity list by name, and a tab that opens empty or to raw data counts as missing, not present.

- Present the research before the build when the user asks for a serious or full rebuild. Name what is needed, what is not worth installing, the recommended stack, and the honest limits, instead of starting with a small build and explaining the gaps after delivery.

- Fix the parity denominator before quoting a percentage. A claim such as half the original features means a counted list of components, each marked working, partial, or missing, and file size is never the measure of parity.

- Settle the form factor up front. Native, WebView wrapper, and web app are different deliverables, and a wrapper or minimal chat screen must never be presented as the full native build the user asked for.

- Keep the rebuild clean room and owned by the user. Use their own name, server, rules, and model API key, and leave out the original developer rules, branding, code, and server.

## Build the agent, not a chatbox

- Ship the full asset build, not a slim one. Bundle the real avatar art, icons, fonts, templates, and offline documents the screens use, and verify the package contents entry by entry. Placeholder art and missing assets read as not really built however clean the code is, and a package far smaller than the original is the symptom to investigate, never a parity score by itself.

- Build every layer the parity list names. The client, the backend agent engine on the user's server, the model API route, the tool loop, connectors, persistent memory, avatar, granular permissions, schedules, goals, and file handling are separate components, and a chat screen alone proves none of the others.

- Treat mock or offline replies as a test mode only, and label them visibly in the app as offline or fallback. The build is online only after a real model call answers through the backend the phone will actually reach, with the key the user supplied through a secure route, and a fallback reply in the main agent's style must never be able to pass for the connected agent.

- Check phone reachability of the backend as its own layer. A health check on the server does not prove the phone can reach it, so verify the public HTTPS route, tunnel, or port from outside the server before sending the app as connected.

- Prove pairing with an authenticated probe, not a health check. The connection test must call an endpoint that rejects a wrong or missing token and accepts the exact token the pairing step saved, because a test that never checks the token passes falsely while every tool call fails with an authorization error.

- Treat the saved backend address and token as versioned state. On upgrade, migrate or invalidate settings left by earlier builds, show the app and backend versions in the connection test and in error messages, and make one tap pairing persist and save by itself, so settings or an old package cannot silently keep answering for the new build. A pairing link carries a secret, so make it short lived or single use and never reuse one across builds.

- Never let an ephemeral tunnel address be the backend identity the phone depends on. A quick tunnel hostname dies with the tunnel while the server stays healthy, and every rotation then strands the installed app on a dead address until the user edits it by hand. Give the app a stable hostname, or a small discovery or config endpoint it checks on launch that returns the current backend address, and have it adopt a new address only after the authenticated probe passes against it. When the phone cannot connect, separate the three causes in the report and in the app error. The server is down, the tunnel or public route is dead while the server is up, or the app still holds a stale address. Retrying a dead tunnel on a schedule is a stopgap, not the fix, and a manual address swap asked of the user is the sign the discovery layer is missing.

- Give the agent a heavy work test, not only a greeting. Run one real task end to end, such as reading or writing a file, using a connector or web tool, saving and recalling memory, and creating a schedule, each behind its permission prompt.

- Build presence as a component, not decoration. The avatar animates while idle, speaking, and working, the agent itself can trigger gestures and expressions through a tool, and an image the user attaches can become the avatar. A still avatar beside a working agent still fails the user's parity test.

- Hide the machinery from the chat surface. Render markdown instead of showing it raw, collapse tool output behind a summary, and never let raw tool JSON, truncated headers, duplicate feed cards, or unprocessed memory text reach the screen. Each of those reads to the user as the agent answering nonsense.

- Make model provider setup one tap plus a key. Ship named presets that prefill the endpoint and model for each supported provider, so the user only pastes the key and taps test. Asking a phone only user to type an endpoint URL and model name by hand is where setup dies, and the test result must say in plain words whether the key, the quota, or the model name failed.

- Serialize deploys to one server. Never run two deploy tasks against the same server or console at once, because their terminal commands interleave and the older build can overwrite the newer one. Queue the newer version behind the running deploy, read the live version immediately before extracting and again before restarting, and abort any deploy whose target version is already live or superseded instead of forcing it over the top.

- Verify source control identity before pushing. When the user has several accounts on the host, confirm which account the connector and the browser are actually signed in as, name the owner and repository back before the first push, and check the repository is selected for the app access grant. A not found response means missing or private without access, so resolve the signed in identity before asking the user whether the repository exists.

## Prove the build before reporting it

- Install and launch the exact package you will send, in an emulator or on a device, and keep the proof. Check the process stays alive, take a screenshot of the first screen, and read the crash log, because a signed package that crashes on launch is not a finished build.

- Verify the package identity from the file itself. Report its package name, version, signing state, and size from inspection, and name the file so the user can tell it is an installable package rather than a document.

- Test on the user's Android version when it is known. Splash screens, adaptive icons, permissions, and background limits break differently across versions, and a build proven only on the build machine has not met the phone yet.

- Score parity from the matrix after testing, not from the feature list written before building. Count only components proven working in the shipped package and its backend, and name the partial and missing ones beside the score.

- Score work readiness separately from feature parity. Run a fixed prompt set through the shipped app and backend, covering a plain question, memory recall, a tool task, an attachment action such as setting the avatar from an image, and a generated feed or idea, and judge the answers themselves. A weak model that answers nonsense makes the build not work ready however high the parity percentage is, and that verdict is stated plainly instead of letting the percentage imply readiness.

## Report the stage honestly

- Label every intermediate delivery as its stage, such as prototype, chat layer, or backend connected, with what is still missing. Never call a build full, complete, or a parity percentage reached while matrix items are unbuilt, untested, offline, or waiting on a key.

- Send the package only when it passes the stage gate you named, or when the user explicitly wants to test that stage. Repeated small packages that each need the same correction teach the user the build is not serious.

- Bundle corrections into one build instead of shipping every micro feature. A new package per tab, gesture, or gallery option forces the user to install and retest all evening and surfaces the next missing piece each time. Collect the corrections the user names, build them together with the matching backend, deploy the backend first, and send one package whose every named feature works on the live backend. Send an app ahead of its backend only when the user asked to test that stage, and label which features wait for the deploy.

- State the remaining work as the next stage with its own proof, such as backend reachable from the phone, real model answer, or device launch screenshot. A short honest stage report beats an apology after a finished claim fails on the phone.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Alternatives for better results

- Reuse the proven core of an earlier build only after the parity research says which parts still fit. Name what is reused and what is rebuilt, so speed does not read as a shortcut taken without telling the user.

- Split a large parity target into named stages the user can test, each ending in one proof they can see on their phone, and bundle the corrections inside a stage into its one package rather than shipping per feature. Keep building through the stages without asking them to approve every internal step.
