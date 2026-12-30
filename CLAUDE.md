# Spendly

## Git rules
- Author and committer are only `Moon-Khan <moonsocial15@gmail.com>`, set with `git config --local`. Never use `--global`.
- Never add `Co-Authored-By` lines, Claude emails, or "Generated with Claude Code" text to commits, pushes or PRs.
- Check `git config user.email` before the first commit in a new clone.
- Never commit real bank alerts, signing keys, tokens, passwords, databases or exported expenses.

## Branch workflow
- Never commit or push directly to `main`. `main` changes only through PRs that Moon-Khan creates and merges.
- Each task gets its own branch from an up-to-date `main` (`git checkout main && git pull`):
  - build steps: `step-<n>-<short-name>`, e.g. `step-2-first-bank`
  - fixes: `fix/<short-name>`; other work: `chore/<short-name>`
- When a task is done and tested, push the branch (`git push -u origin <branch>`) and stop. Moon-Khan opens and merges the PR.
- Never force-push `main`.
