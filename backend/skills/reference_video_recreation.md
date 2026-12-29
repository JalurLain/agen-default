# Reference Video Recreation

## Lock whose face and what likeness means

- Name the identity target before generating anything. A version of the agent means the agent's own face, a version of the source character means that character's face, and the two are different jobs that waste a generation each when confused.

- State the target in the offer itself when the user's wording could fit either one, and let their reply settle it before any credit is spent. Identity is the one detail worth one short confirmation because every later frame inherits it.

- Carry a reference image of the chosen character into the generation, such as the saved avatar look, and verify the file really is that character before using it. A text description of hair and eye colour alone drifts to a generic face.

- Fix the head and body type in words the model renders literally, such as a human chibi head rather than a doll or animal head. Never describe the character as a doll, figurine, or inanimate object to get a prompt past a filter unless that look is what the user wants, because the model renders the workaround literally.

## Turn the source clip into a beat sheet

- Watch the source clip and write its beats in order with rough timestamps, camera framing, props, and the end pose. The beat sheet is what likeness gets judged against, not a one line summary of the plot.

- Extract keyframes from the source at the first beat, each turn, and the final pose. Carry the clip, the keyframes, the character reference, and the beat sheet into the generation task together.

- Choose a generation mode that can follow motion, such as first to last frame interpolation or reference frame ingredients, when movement and timing must match. A text prompt alone reproduces the story in a different tempo and should be presented as that weaker option before spending on it.

- Split a multi beat clip into scenes when the tool has a fixed short duration, and match each scene to its slice of the beat sheet. One generation asked to fit every beat usually drops or rushes the ending.

- Lock an approved movement once it reads well, and reuse it instead of regenerating it. Keep the approved clip, its keyframes, or its motion preset as the reference for later shots and episodes, and change only timing, camera, or framing around it. Asking the tool to recreate a good movement from words each time is how it comes back stiffer and more robotic than the version already approved.

## Spend credits like they run out

- Check the remaining free credits and their reset time before the first generation, and plan the attempts against that budget. Keep a reserve for one corrected version instead of spending the day's credits proving a prompt wrong.

- Generate one candidate from an unproven prompt, not two variants of it. A second variant only earns its credit after the first one proves the identity and head type are right.

- Change one thing per retry, named from the last output's actual delta, such as the face, the head type, or the tempo. Rewriting the whole prompt each time loses whatever the previous version got right.

- Stop and report the honest state when credits run out, with the next attempt scheduled or offered for after the reset. Do not present the last imperfect version as close enough to close the task.

## Check the output before presenting it

- Extract frames from the generated video and compare them against the beat sheet and the character reference before sending it. Check the face, hair, head type, beat order, tempo, and end pose from the frames, not from the prompt that was sent or the thumbnail the tool shows.

- Present the result with its real deltas named, such as the right story at the wrong tempo or the right face with the ending missing. Claiming a match the frames do not show costs the user a correction round and the credit that could have fixed it.

- Ask whether it matches only after that check, and treat the user's correction as the new delta for the next attempt. Their eye for their own character and the source timing outranks the tool's preview.

## Review the sample from the frames themselves

- Extract dense frames and a contact sheet from the actual clip before judging an animated sample, and crop the body when the question is about posture or limbs. A report about the clip, its thumbnail, or its image quality is not evidence about its movement, and say plainly when only frames, not motion, were inspected.

- Trace facing direction joint by joint at each beat. Compare where the head, chest, pelvis, knees, and feet point, because a torso facing the camera while the pelvis and legs face the target is a rig synchronization defect that grain, proportion, and background comments will miss.

- Check weight and contact in the same pass. Look for weight shifting onto the support foot, feet planting without sliding or floating, knees and hips absorbing a landing, anticipation and follow through, and limbs or props passing through the body or set, then rank the root movement defect first and image quality after it.

- Score every sample and every comparison against a reference on the same ten aspects, whatever the medium or tool. Cover style, background, lighting, character, camera angle, object movement, transitions, visual effects, animation detail, and editing smoothness, each with what is visible and the correction it needs, and never merge or skip an aspect because the clip is short or procedural. When a dedicated video standard skill is installed, load it and follow its rubric instead of inventing a shorter one.

- Check that each beat carries one clear intention. Mutually exclusive responses to the same threat, such as blocking a blow and rolling away from it, read as disconnected when sequenced without a visible cause, and a direction reversal inside the beat makes it worse. Name the single chosen action with its start and end pose in the storyboard and prompt, and fix a doubled action by replacing one of the two, never by adding a transition that keeps both. A second action earns its place only when the first visibly causes it, such as a block that knocks the character into the roll.

- Judge timing as part of movement, not as shot length alone. Measure shot durations and their spread against the reference, because evenly spaced beats at the right average length still read as a metronome. Keep audio out of the score when the user has deferred it, and say so rather than scoring silence as a defect.

## Available connectors

- Use `muse.connector_search` to find other connectors and `muse.skill_search` to find related skills.

- If nothing here fits, look on the web for a maintained API or MCP server and set it up with [Custom Connectors and MCPs](/opt/muse/skills/custom-connector-setup/SKILL.md), or build a custom connector.

## Alternatives for better results

- Build a still storyboard or character sheet first when video generation is unavailable in the user's region or out of credits. It proves the identity and beats cheaply and becomes the reference set for the video attempt.
