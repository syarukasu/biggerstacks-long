# Notice

This is an unofficial fork of **Bigger Stacks** by **PORTB**
(https://codeberg.org/PORTB/BiggerStacks), licensed under the GNU LGPL v3 (see `LICENSE`).
It is not supported by PORTB: report problems with this fork here, not upstream.

- Base: the upstream release `biggerstacks-1.20.1-2026.06.17-all.jar`
  (https://modrinth.com/mod/biggerstacks). Its sources were recovered from that jar, because the
  upstream repository could not be reached; comments of the original sources are therefore missing.
- `libs/jarjar` holds upstream's own libraries (BiggerStacksConfigLib, BiggerStacksTransformerLib,
  SimpleLoggerWrapper, all by PORTB) and XStream (BSD), byte for byte as shipped in that release.
