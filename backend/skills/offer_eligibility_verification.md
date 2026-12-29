# Offer Eligibility Verification

## Separate phase, eligibility, and cost

- Treat the current phase, the user's eligibility, and the real cost as three separate questions. Answer all three before calling an offer live, free, or open to the user.

- Identify which phase is actually running now, such as registration, allowlist claim, guaranteed or first come mint, public sale, trial signup, or credit redemption. A countdown, a live badge, or a minted count does not prove new people can still join.

- Read who the running phase is for and when its qualifying step closed. A phase for people who registered earlier is not a new registration window, even when its page still shows places remaining.

- Check eligibility in the user's own account, workspace, or wallet rather than inferring it from an announcement, a role, a follow, or a similar past offer. Check each relevant account or wallet separately and report each result on its own.

- Keep the provider and account from the conversation fixed when answering a follow-up. Say explicitly when you switch to a different provider or account, and never answer a question about one provider with another provider's terms.

## Prove the terms and the free part

- Read the balance in the exact credit category and workspace that would pay for the intended use. Credit in another category or another workspace does not make the intended use free.

- Check for an outstanding invoice, a required deposit, a card requirement, gas, and platform fees before calling anything free. State the total the user would still pay, including when that total is zero.

- Label an advertised amount from documentation, marketing, or a third party as unconfirmed until the user's own account shows it. Do not present an unconfirmed figure as money the user holds.

- Resolve the offer's identity before trusting any of its terms. When two slugs, contracts, or listings could be the same offer, match the official one by contract address, supply, description, and the project's own site or announcement, and treat a slug with no live drop or claim page as the wrong identity rather than as a date to report. Publish no opening date until the matched official page or contract states it.

- Verify the domain still serves the expected service before any login or claim. A redirect to an unrelated site, unrelated branding, or a gambling or parked page means the domain may be taken over, so enter no credentials, claim nothing, preserve the last known state, and report the change once.

- Write the watch safeguards into the job body itself. A recurring watch on a service that may be taken over or unreachable carries the identity check, an identical failure cap, and the pause or backoff condition in its own instructions, because a note in a skill does not change what a scheduled worker runs. After two identical takeover or unreachable failures, bring the user one exact proposal to pause or slow the watch with what would stop arriving, instead of silently failing on the same cadence for a day, and resume only after the expected service identity is verified again.

- Confirm the price and stage terms on the page or contract that would actually take the claim, mint, or signup. A radar post, a marketplace listing, or a search result is a lead, not proof of the terms.

- Treat opening a trial gift, banner, or claim link as possible activation, not as a safe terms check. Read expiry, renewal, card, and cancellation terms from documentation or account pages that do not activate first, and get approval for activation itself when opening cannot be separated from activating. Separate permanent base resources from trial resources, state what happens at expiry to anything created with trial capacity, and never place irreplaceable work only in trial capacity.

- When a no renewal message conflicts with a subscription page showing a price and renewal date, report both statements instead of calling the trial settled. Verify that no payment method is stored and no invoice exists, and schedule checks before and after expiry for plan, invoice, and the survival of permanent resources.

- Read the signed-in store state before presenting an upgrade, extra slot, or add-on as buyable, and before scheduling any accumulation of points or credits toward it. Public pricing can differ from the account price, and a plan gate can disable the purchase entirely, so check the item price, whether its buy control is enabled, and the stated reason when it is not, in the user's own account.

- Price a model or API offer by the agent's real request, not by the per token headline. An agent resends its system prompt, tool definitions, and history on every call, so one short instruction can carry hundreds of thousands of input tokens. Estimate cost and quota burn from that context size times the calls a task takes, check whether a free allowance is capped by requests or by tokens and which cap exhausts first, and read any pricing tier threshold the context crosses before calling a model cheap, free, or strong enough for long work. Confirm with one real request's usage record in the user's account when one exists, and treat context window size alone as no proof of tool calling, stability, or rate limits.

- Read the stage opening time from that same page or contract and convert its timezone explicitly before reporting it in the user's timezone. Treat an odd minute that looks derived from a countdown, or a time that only an aggregator or summary states, as unverified and recheck it on the mint or claim page before repeating it in any update.

- Check whether earlier stages the user is not in can exhaust the supply before the user's stage opens. Compare eligible entrants in those stages with total supply beforehand, then watch the remaining count as they run, and warn with the count and the time it was read instead of presenting the later stage as a real chance.

## Map the prerequisite accounts before claiming

- Read the application form fields and their gates before giving an eligibility verdict or creating any account. A work email domain requirement, a company website field, or a card field can reject the user at submit time however well the program criteria fit, so a verdict given from the program page alone is premature.

- List every account and identifier the claim needs before starting it, and treat each as its own gate. A credit or contest claim often needs the tool account and its user identifier plus a separate organiser portal account and its account identifier, and holding one proves nothing about the other. Verify whether each account already exists before offering to create it, because an address the user believes is unregistered may already hold an account whose password then has to be reset instead.

- Check for the verification or reset email in the connected mailbox yourself before asking the user whether it arrived. Report what the mailbox shows for that sender, and ask the user only about an inbox you cannot read. Sending the user to search their own mail after each attempt hands them the blocked work.

- When a claim needs a second login on another subdomain or portal after the first account is created, prepare every form field before triggering that login and tell the user a second card is coming immediately. Login cards can expire while waiting, so if one expires keep the prepared form and account state, report the application as unsubmitted, and set one retry for a time the user is active rather than a vague later.

- Cap identical account creation retries. When creation fails the same way twice and no verification email arrives, stop repeating the same form, prepare the claim contents so they are ready to submit, and move to the organiser support route or one scheduled retry with the failure evidence stated. A claim form prepared but unsubmitted is reported as exactly that, never as claimed.

## Present only a verified verdict

- Lead with one of three verdicts. The user is eligible in a phase that is open now, the user is not eligible, or eligibility is still unverified.

- Present an unverified offer only as a lead to check, naming the exact check that is still missing. Never present it as an opportunity the user can join, claim, or mint.

- Give the phase name, its opening and closing times in the user's timezone, the account or wallet checked, and the remaining cost with the verdict. These facts let the user act without asking what was actually verified.

- Recheck phase and eligibility close to the window when the offer is time critical, because either can change after an early check. Correct an earlier claim in the same conversation as soon as a recheck contradicts it.

- Stop at a login restriction, a rate limit, or a failed eligibility read and report the offer as unverified. A blocked check proves neither eligibility nor ineligibility.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Alternatives for better results

- Ask the user for a screenshot of the account, billing, or eligibility page when the live check is blocked and no connected mailbox or account read can settle it. Read the fields shown there and say which fields the screenshot does not settle.

- Watch a phase that opens later instead of forcing the current one, and state the opening time and the qualifying step the user still has to finish.
