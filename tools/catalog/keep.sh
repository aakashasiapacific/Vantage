#!/bin/bash
# keep.sh "message" file...   Adds files to the lists branch, trying again if another job was faster.
M="$1"; shift; git config user.name "github-actions[bot]"; git config user.email "41898282+github-actions[bot]@users.noreply.github.com"; W=$PWD
for n in 1 2 3 4 5 6 7 8; do
  D=$(mktemp -d); if git fetch -q origin lists; then git worktree add -q --detach $D/l FETCH_HEAD; else git worktree add -q --orphan -b lists-$n $D/l; fi
  cp -r "$@" $D/l/ && cd $D/l && git add -A && (git diff --cached --quiet || git commit -qm "$M, $(date -u +%F)") && git push -q origin HEAD:refs/heads/lists && exit 0
  cd "$W"; sleep $((n*4))
done; exit 1
