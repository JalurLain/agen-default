# Social Whitelist Registration

## Preflight the account and the task

- Read the exact registration task from the project's own post or page before acting. Note each required action, such as follow, like, repost, reply, quote, or a wallet address in a set format, plus the deadline and the stage the registration qualifies for.

- Check the status of the user's accounts on that platform in memory and account files before opening a login. Start with an account that can still post, and never begin with a suspended, write-restricted, or dead account just because its login is the saved one.

- Name the chosen account and its login identifier in the browser task assignment. A browser task that picks its own saved login can spend the attempt on the wrong account and trigger a code request for an inbox nobody can read.

- Confirm the wallet or identifier to drop is the one the user chose for this registration. A wrong address in a public reply can waste the entry even if the reply is later edited or deleted.

## Complete and prove the actions

- Do the required actions in the order the post lists them, then read the reply or post back from the account. Report the live link or a screenshot as proof, not the click that submitted it.

- Check for an existing reply from the account before retrying a submission whose result was uncertain. A second wallet drop can look like spam and can disqualify the entry.

- Report each required action as done or not done. A like and repost without the wallet reply is not a registration.

## Carry a blocked login yourself

- Treat a blocked login as your problem to route around, not as work to hand back. Try each distinct route once, such as a fresh browser session, clearing only that site's cookies while preserving other sites' sessions, or another browser surface already available to you.

- Check the product documentation and the actually connected browser surfaces before declaring a route impossible, especially on a phone. Extension capable mobile browsers exist, and a flat claim that no phone route exists sends the user through steps that cannot work and then contradicts their screenshot.

- Treat the user's own browser as a route only after proving you can drive its tab. A banner saying the browser can be used, a permission toggle, or the user opening the site themselves does not prove agent control, and the site session must already be signed in inside that tab. Report which of those layers are actually proven instead of saying the site is open when the user opened it.

- Ask the user only for what only they can supply, such as entering a password on a secure card or approving a code. Do not present doing the whole registration from their own phone as the plan, and do not repeat that suggestion after each failed route.

- When a temporary login restriction or bot check blocks every route, schedule one automatic retry after the restriction should lift and before the registration or mint deadline. State the retry time and report its result either way.

- Stop retrying when the platform shows a lockout, attempt warning, or rate limit, and say plainly that the registration was not sent and which window it affects. A clear failure before the deadline beats repeated attempts that extend the restriction.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Websites

- Use the project's own post or page through `browser.browse` for the registration task itself. Carry the chosen account, the exact wallet or identifier, each required action, and the deadline into the task, and have it return the live reply link as proof.

## Alternatives for better results

- Register early in the window when the account is already signed in and working, rather than close to the stage the registration qualifies for. Login restrictions are cheapest when there is still time for a scheduled retry.

- Verify the resulting eligibility on the mint or claim page after registering when the project publishes a checker. A completed social task does not prove the wallet reached the allowlist.
