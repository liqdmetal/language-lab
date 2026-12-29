# Experimental language checks

The core uses Quod, Blood, Edict and Fire. These four additional experiments operate on synthetic fixtures or saved results. They are independent of the permission check.

Run `sh micro/lanes/check.sh` from the repository root after the core build and replay. Put the following tools on PATH and install baml-py 0.226.3 with Pydantic 2 in the active Python environment.

- **Poly v1.8.1** checks the finite [approval model](approval.poly). The initial state is Pending. Only an approved request can be delivered. Completed and Cancelled have no path back to Approved. The check explores four states and compares 16 transitions. The negative control permits a second delivery and must expose an at-most-once violation. This model is a specification. The runtime still has no durable delivery queue.
- **BAML 0.226.3** generates a Python parser from [the enum definition](baml_src/expert.baml). The [offline differential test](check_parser.py) uses no provider. The parser normalized the text "not SUM" into SUM. Only exact domain-specific labels pass the additional guard. Keep the guard even when constrained generation is enabled.
- **Promise epoch-2026.13** compiles [a native status counter](inspect.pr). It accepts one status per line. The runner compares its counts against the host and checks an unknown status.
- **Jac 0.40.4** runs [a desktop audit](audit.jac) over the saved ledger. It checks executor names, missing artifacts and results on unsuccessful events. It has no execution permissions in the assistant.

For the Poly source build, install dependencies with `npm ci --ignore-scripts` in the tagged source tree, then run `npm run build`. Expose the built packages/poly-check/dist/src/cli.js as the poly executable. The Jac first run may extract a large desktop runtime cache.
