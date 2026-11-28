# Zero-cost stack

Rule: every tool and service is free, from development to deployment.

| Need | Free choice | Limit to know | Free backup |
|---|---|---|---|
| Backend server | Oracle Cloud Always Free ARM VM (2 OCPU, 12 GB) | Sign-up needs a Visa / Mastercard for an identity check (refunded hold); ARM capacity can be out of stock, retry | Render free web services + managed free tiers below |
| MySQL | On the VM | — | Aiven free MySQL |
| MongoDB | On the VM | — | MongoDB Atlas M0 (512 MB) |
| Redis | On the VM | — | Upstash Redis free / Aiven Valkey free |
| Kafka | On the VM (single node, KRaft) | — | Aiven free Kafka (no card, 250 kb/s, 5 topics) |
| Frontend hosting | Vercel Hobby | Personal, non-commercial | Netlify free, Cloudflare Pages |
| HTTPS + domain | DuckDNS subdomain + Let's Encrypt | — | sslip.io with the VM IP |
| Email | Mailpit locally; Brevo free plan (HTTP API) deployed | About 300 emails/day | Gmail SMTP (not from Render free: SMTP blocked) |
| LLM | Ollama locally; Gemini API free tier deployed | Rate limits; free-tier data may be used by the provider, send demo data only | Groq free tier |
| Monitoring | Prometheus + Grafana (open source) | — | Grafana Cloud free |
| Load tests | k6, Lighthouse | — | — |
| CI / quality | GitHub Actions, SonarCloud (free for public repos) | Repo must be public | — |
| Containers on Mac | Docker Desktop (free for personal use) | — | OrbStack (personal), Colima |

Mac (M1) and the Oracle VM are both ARM: use arm64 Docker images.
