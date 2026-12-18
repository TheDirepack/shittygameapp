---
id: "2026-12-18-shittygameapp-the-agents-skills-symlinks-into-ag"
type: "gotcha"
status: "active"
confidence: "inferred"
updated: "2026-12-18T03:41:51Z"
tags: []
supersedes: []
sources: ["observed twice 2026-12-17"]
---

shittygameapp: the .agents/skills/* symlinks into ~/.agents/library (including shell-strategy, category infra-devops, which this project loads) sometimes disappear from disk during a session; git then shows them as deleted. Restore with ln -sfn /home/max/.agents/library/skills/<name> .agents/skills/<name> and commit the restoration instead of committing the deletion — the library index still lists them and the project binds them via .agents/library.json categories.
