# Recursive arrays in Rattle (#452)

Copy this directory to `tests/programs/value` in the Rattle source tree
tested at 3275fd768 with #1192, then run
`bazel test --jobs=1 //tests/programs/value:all`. The baseline, interpreter
and native tests passed on Linux x86-64.

The example clones a nested array and compares both equal and unequal
trees. The proofs use a structural size that strictly decreases when
visiting a child. Equality only needs the left tree to decrease.
These are handwritten termination proofs for derived Drop, Clone and
PartialEq. Automatic derivation and maps with tuple entries remain open.
