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

## Where the map case stops

In a scratch copy, add `Map(Vec<(String, Value)>)` to the enum. Extend
the size function with one plus a sum over the entries, counting one
plus the size of each value. Run `bazel run //tests/programs/value:value.dev`.
The array proofs still work. The remaining goals are `clone-in-Map-ends`,
`eq-in-Map-ends` and `drop-value-field-0-ends-2`.

Inspecting the expected type inside the vector element proof shows that
the derived tuple contract for Clone requires **every** Value reference
to have size below the current limit. PartialEq requires this for every
pair of references. That includes the parent itself when the limit is
its size. Knowing that the vector contains a particular pair cannot
establish either universal bound.

A candidate fix is to generate termination conditions for the actual
tuple fields being cloned or compared. Test that change with a nested
map before attempting automatic size synthesis. Drop needs separate
inspection. This diagnosis applies to the tested revision.
