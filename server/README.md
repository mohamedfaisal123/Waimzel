# Waimzel rooms server (source only)

Cloudflare Worker with one Durable Object per room. Relays the existing room lines between the host phone and guest phones.
Status: written, NOT deployed, NOT tested end to end. Needs a Cloudflare account with a verified email.
Room code finds a room only. Authorization is a per-session token issued by the server and bound to a seat; the host needs the hostKey from POST /create.
A modified client can still cheat inside a game, since the host phone runs the rules.
