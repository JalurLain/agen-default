# Guided Self-Hosted Agent Setup

## Name the surface before giving steps

- Separate the surfaces that share a name before answering where a key, setting, or login lives. A hosting platform, an app installed on that platform, a cloud instance, and a self-hosted instance are different surfaces with different menus.

- Separate the credentials by what each one opens. A provider key, a router key for the agent, a server management token, and a dashboard password are not interchangeable, so name which one the current step needs and where it is created.

- Ask which surface the user means when a short question fits two of them and the answer differs. Do not answer for the surface most recently discussed when the user named another one.

- Check the app's own settings and documentation before declaring it cannot do something. A field meant for one route, such as a custom model file URL, does not prove there is no external provider option elsewhere in its settings.

- Check where the agent actually runs before giving a base URL. A cloud-hosted agent cannot reach an address that is private to the user's network, and an agent on the same server should use the local address.

- Check what access the hosting surface actually offers before sending the user to an SSH form or a terminal script. A hosted or container agent may have no SSH server, no sudo, and no inbound port at all, in which case no username or key the user invents will connect. Look first for the platform dashboard secret editor, such as a Keys or environment variables page, because that is often the only phone reachable place to enter a provider key, and only fall back to SSH or a hidden input script when that access is proven to exist.

## Give one phone-sized step at a time

- Open every paste step with the destination app or surface in capitals on its own first line, then give one paste block and nothing else to paste in that message. Name the prompt or input box it belongs in, because a prompt for the agent chat, a shell command for the phone terminal, and a shell command for a server session look alike in a chat bubble and fail in each other's homes.

- Read the user's screenshot before giving the next step. Confirm the prompt, the working surface, and the last output line from what the screenshot shows rather than from what the previous step expected. After one paste lands in the wrong app, ask for a screenshot of the destination screen and check it before sending each next paste block for the rest of the session.

- Keep command output short enough to fit one phone screenshot. Tail at most about thirty log lines, filter to the time of the test or the error text, or print a summary line instead of dumping a whole log the user then has to page through.

- Prepare scripts and check their syntax before asking the user to run them. Say what the script will do, what input it will ask for, and what a successful last line looks like.

- Verify every command flag against the installed version help or its documentation before giving the command. A guessed flag costs the user a full screenshot round trip and can send the test down a different route, such as a gateway path, than the one meant to be tested.

## Keep access private and passwords usable

- Keep a new dashboard bound to the server itself or to a private network until its default password is changed. Never expose it publicly while a factory password still works.

- Check how a chosen password will actually be applied before offering a way to enter it. A password saved in secure storage cannot always be read back into a server terminal, so offer hidden terminal input or a temporary password the user replaces at first login when that is the working route.

- Copy every hostname, link, and opaque identifier from the source output exactly instead of retyping it. One wrong character in a private hostname looks like a DNS failure on the user's phone.

- Recheck the exact link you sent against its source before asking the user to change device settings. When the user reports a link does not open, your own sent link is the first suspect, ahead of their DNS, network, or app state.

## Prove each layer separately

- Report each layer as proven or unproven on its own. A running process, an open port, a model list, a connected provider, a working fallback route, a chat reply, and a successful tool call are separate claims.

- Treat a model list as a catalogue, not proof the models answer. Treat a connected provider as saved credentials, not proof its route survives a noninteractive call.

- Name the provider or model that actually answered a fallback test. A fallback reply proves the fallback path and leaves the earlier routes unproven.

- Treat the request format and the calling client as layers of their own. A provider may accept one endpoint format and refuse another, or accept a recognized interactive client and refuse a router calling on its behalf, so a rejection on one route is not proof the key is dead and retrying that same route will not change it. Test the direct route through an accepted client and format before replacing keys or rebuilding the setup, and check which format each runner or command actually sends before using it as the test.

- Treat each calling surface of the same agent as its own client. A command line test can pass while the app or gateway session the user actually chats in is refused, and a profile primary model can be overridden by a per session model choice that still points at an exhausted provider. Prove the provider in the exact surface the user will use, in a fresh session, with a tiny test message there, and check the session model selection before declaring the setup working. When that surface fails, read its logs filtered to the error text before guessing, since the provider error code separates a refused client from a bad key or a long prompt.

- Split the roles when one surface is refused and another is proven, after confirming the refused client is already the latest version. Put a working fallback model as primary for the refused surface so chat stays alive, and keep the proven route for the heavy work it passed on.

- Test tool calling explicitly before calling an agent working. A chat reply alone does not prove the agent can run commands or use its tools.

- Stop at the layer that failed and say what remains unproven when the user pauses. Resume from that layer instead of re-proving the layers already shown to work.

## Cap context before it burns quota

- Treat whole file reading as a setup defect, not a prompting preference. A free daily allowance still drains when the agent loads whole files and long session history into every call, so cap it in two layers together. Set the agent config limits for auto loaded context files, single file reads, and tool output size, verifying the exact key names against the installed version, and put the reading rules in the project instruction file the agent loads on its own. A chat instruction to be economical is forgotten, and a config cap without reading rules only truncates the same wasteful reads.

- Write the reading rules so the agent decides for itself. It names the relevant folder and files from the task and the project structure, starts from file names and a keyword search, reads only the matching range with an offset and a limit of about two hundred lines, and never reads a whole file over that size or a whole folder. It asks the user only when the choice changes the outcome materially or the action cannot be undone, and otherwise states its assumption briefly and works.

- Discover the paths from the agent, not from the user's memory. Have it report its working folder, profile home, config and instruction file locations, and project folder as a short path list, or read them from the user's screenshot, because the user often does not know where the agent saved anything and a rule written into the wrong profile or project folder changes nothing. Check whether the project instruction file exists at all before assuming the rules are loaded.

- Prove the cap took effect before calling it fixed. Back up the config, verify the new values read back, then start a fresh session so the new config and instruction file load, run an ordinary task, and compare its token usage with the earlier burn. Installed and verified values with no fresh session usage check leave the saving unproven.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Alternatives for better results

- Offer a choice between a private network route and an SSH forwarding route when a dashboard must stay off the public internet, and say what each one requires the user to keep running.

- Move diagnosis to a direct server session when a web console stops executing commands. Prove the console is stuck with a harmless echo first, and get the user's approval before any restart that interrupts running services.
