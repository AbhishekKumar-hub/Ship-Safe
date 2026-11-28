# Setup (do this before Day 1)

Everything here is free. Your Mac is an Apple Silicon M1 (ARM).

## 1. Install tools on the Mac
```bash
# Homebrew (skip if `brew -v` works)
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

brew install --cask temurin@21      # Java 21
brew install maven node@20 git k6 ollama
brew install --cask docker          # Docker Desktop (free for personal use), or: brew install --cask orbstack
```
Open Docker Desktop → Settings → Resources → Memory: **8 GB** (16 GB Mac) or **6 GB** (8 GB Mac).

## 2. Local AI model (free)
```bash
ollama serve &                      # if the Ollama app is not already running
ollama pull qwen2.5:7b              # 16 GB Mac
# or
ollama pull llama3.2:3b             # 8 GB Mac
```

## 3. Check versions (send this output to Claude at the start of Day 1)
```bash
sw_vers -productVersion
sysctl -n hw.memsize | awk '{print $1/1024/1024/1024 " GB RAM"}'
java -version
mvn -v | head -1
node -v
docker -v
docker compose version
k6 version
ollama list
```

## 4. Free accounts
- [ ] GitHub: create an empty **public** repo `shipsafe`, then in this folder:
  ```bash
  cd ~/shipsafe
  git init -b main
  git add .
  git commit -m "docs: project plan, design and Claude setup"
  git remote add origin https://github.com/AbhishekKumar-hub/shipsafe.git
  git push -u origin main
  ```
- [ ] Vercel Hobby, signed in with GitHub
- [ ] Oracle Cloud Always Free: home region **Mumbai or Hyderabad** (cannot change later).
      Create instance → Ubuntu 24.04 → shape **VM.Standard.A1.Flex, 2 OCPU, 12 GB** → download the SSH key.
      If it says "out of capacity", try again later.
- [ ] DuckDNS (sign in with GitHub): create a subdomain like `shipsafe-abhishek` → point it to the VM public IP
- [ ] Google AI Studio: create a **Gemini API key** (no card). Optional backup: Groq API key
- [ ] Brevo free account: verify your email as a sender, create an API key
- [ ] Put keys in `~/shipsafe/.env` (copy from `.env.example`). `.env` is git-ignored — never commit it.

## 5. Starting each build session
```bash
cd ~/shipsafe
claude
```
Then type `/start-day 1` (or 2, 3 …). End with `/end-day`.

Useful commands inside Claude Code:
| Command | Use |
|---|---|
| `/start-day <n>` | Read the plan, check the repo, list today's tasks |
| `/end-day` | Tests, commits, tick the plan, interview notes |
| `/new-endpoint <METHOD path> <purpose>` | Add an endpoint the project way |
| `/write-tests <class>` | Focused tests |
| `/explain <file or flow>` | Simple explanation for interview prep |
| `/perf-check <optimization>` | Honest before / after measurement |
| `/adr <title>` | Record a design decision |
| `/challenge <problem>` | Log a real problem and its fix |

Subagents: ask "use the code-reviewer agent" before committing, or "use the interview-coach agent on the flag service".

Permissions: Claude Code will ask before running commands. Choose "always allow" for safe ones you trust
(`mvn`, `npm run`, `docker compose`, `git status/diff/add/commit`), or set them with `/permissions`.
