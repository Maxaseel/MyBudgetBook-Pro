<!-- coderabbit-ai-generated:v1 -->

# Quality baselines

The quality checks use per-module XML baselines for existing findings. This refresh starts from `64f97e2`, where both tools failed. It records the remaining existing findings so the checks can report new violations without requiring a repository-wide rewrite alongside the CSV import fixes.

The statement parser, its tests, and the CSV import screens and view model are not given new baseline exceptions. Their formatting and analysis issues were handled in source. The remaining baseline entries include older dashboard and export code, test formatting, and findings in other modules. Rule configurations and Git hooks remain active.

Run `./gradlew --continue ktlintCheck detekt` to verify the checked-in baseline. When deliberately refreshing it, run `./gradlew ktlintGenerateBaseline detektBaseline`, inspect additions against the original findings, and remove entries for changes that should be fixed in source. Commit the XML as reviewed data; do not use a refresh to hide a new finding.
