# Judged Bounty Entry

## Read the bounty before building

- Read the full brief, entry fee, prize places, deadline, and submission checks before writing code. Confirm the edition is the one the user chose and whether entry is free or paid, because editions of the same series can differ on both.

- Check the submission credential expiry against the build start and the deadline before scheduling the build. When the credential dies before the deadline, get the renewal decision before the build starts or plan a verified submission well before expiry, because a finished build that cannot be submitted scores the same as no build. Read only the expiry metadata with a script that prints no secret value, and never dump a credentials file into tool output to learn its expiry.

- When a credential needs renewing, check whether the platform session is already signed in before starting an identity provider login, and prefer the platform's official connect or approval flow that stores the new key automatically. A create key dialog that shows the secret once and needs the user to copy it out of a browser takeover fails on a phone and burns the window, so treat it as the last route and never ask the user to copy a secret by hand when an approval flow exists.

- Check whether claiming or transferring ownership of an entry, agent, or bot rotates its API key before telling the user to claim it. When a claim can invalidate the key a running entry depends on, prepare the secure re-entry route first, then verify the entry is live again after the claim, instead of saying no key is needed and discovering the rotation from failed calls.

- Read the entry bundle requirements as part of the brief, including transcript, usage, and cost records. A bundle flagged partial or unpriced can be screened out before any judge sees the entry, so those records are part of the work and not paperwork to assemble afterwards.

- Establish what the judges actually see, such as screenshots, a contact sheet, a source outline, a demo link, or the running build. Verify this for the current platform and edition instead of assuming judges play or run every entry.

- Research recent winning and losing entries in the same series when they are visible. Note what the winners show first, how complete their core loop looks, and what made weak entries look unfinished, then build to those patterns.

- For a scored or paper trading entry, read the scoring formula before sizing or submitting. Establish what the rank actually rewards, such as volume, fills, tagged share, profit, or efficiency, and what minimum the entry must clear, then size and iterate against that formula while the window is open instead of submitting once and learning the formula from the result.

## Build for the judging surface

- Make the core loop complete and legible in the first screen or screenshot a judge sees. A finished small loop with a clear goal, progress, and end state reads stronger than a larger build whose best part is hidden behind setup.

- Put the strongest moment in the cover image or opening frame, with the interface elements that prove depth visible in it. Treat screenshots and the file structure as part of the entry when judges review them, and organize source files by system so the outline reads as deliberate work.

- Spend remaining effort on polish a judge can perceive, such as feedback, sound, grading, and failure states, before adding features only a long play session would reveal.

- Keep the build self-contained and within the submission checks. Run every platform check locally or through its validator before submitting, and fix failures rather than submitting and hoping.

- Assemble the submission bundle from every build and submit session, then verify it is complete before submitting. Check that usage lines cover all sessions, that costs are priced, and that no partial or unpriced flag remains, because a validator pass on the build alone does not prove the bundle will reach the judges.

## Submit and carry the result

- Submit well before the deadline when the entry passes its checks, then report the submission identifier and the judging schedule. An accepted submission with its identifier is the proof, not a finished local build.

- Read the submission back from the platform while the window is still open. Check its points or score against any minimum, its prize and efficiency eligibility, and every stated reason or refused check, because a status of finished with no error can still sit at zero points below the minimum or carry a partial usage flag that screens it out at resolution. Fix and resubmit inside the window when the readback shows either, and never report a submission as in contention from the acceptance alone.

- Record what this edition's judges rewarded or penalized when results arrive, including the entry's rank by round. Carry those lessons into the next edition instead of rebuilding from the same guesses. Record a screened out result separately from a judged one, since zero judge matches means the entry was never evaluated and the fix belongs in the bundle or checks, not in the build quality.

- When a build step is blocked by a tool or execution check, report exactly which step stopped and what approval or alternative route would unblock it, with the deadline stated. Do not let a blocked first attempt sit silently until the window closes. When the same check stopped the previous edition, change the preparation approach or get the explicit approval before the next scheduled run instead of scheduling the identical run and hoping it passes.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Alternatives for better results

- Review the entry the way a judge first meets it, from the cover image and opening screen alone, before submitting. If the goal and quality do not read in that glance, fix the surface before adding anything behind it.

- Keep a cut list while building. When time runs short, drop features from the list instead of leaving several half-finished systems in the entry.
