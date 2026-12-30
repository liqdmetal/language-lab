# Recursive arrays in Rattle (#452)

Copy this directory to `tests/programs/value` in the Rattle source tree
tested at 3275fd768 with #1192, then run
`bazel test --jobs=1 //tests/programs/value:all`. The baseline, interpreter
and native tests passed on Linux x86-64.

The example clones a nested array and compares both equal and unequal
trees. The proofs reuse the compiler-generated `Value-size` from the contracts module. The handwritten lemma shows that this measure strictly decreases when
visiting a child. Equality only needs the left tree to decrease.
These are handwritten termination proofs for derived Drop, Clone and
PartialEq. Automatic derivation and maps with tuple entries remain open.

## What the checker verifies

`member_bound` works for any list and natural-number weight function.
An element selected by index weighs at most the sum of the list weights.
`smaller` uses the generated `Value-list-weighs` and `Value-list-view-back`
equations to relate that sum to the array constructor's size. This gives
the strict decrease used by all three derives.

`entry_bound` applies the same result to the second field of a pair when
the key contributes zero weight. The checker verifies this lemma separately.
The array runtime test does not exercise the tuple derive. Applying the
lemma there still requires a contract tied to the selected entry.

## Where the map case stops

In a scratch copy, add `Map(Vec<(String, Value)>)` to the enum. The original experiment used the handwritten size in commit `3344531`. Run `bazel run //tests/programs/value:value.dev`.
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

## Recursive map controls

For each field below, I tried three sets of derives on a total enum with
a null variant and a single recursive field. The test used an empty
`proofs/` and `fn main() -> u8 { 0 }`. These are compiler diagnostics
from 15 trials at the revision above. No trial passed.

| Recursive field | Drop | Drop + Clone | Drop + PartialEq |
|---|---|---|---|
| `Vec<Value>` | needs size | needs sizes | needs sizes |
| `Option<Box<Value>>` | needs size | needs sizes | needs sizes |
| `Vec<(String, Value)>` | needs size | needs sizes | needs sizes |
| `HashMap<u8, Value>` | needs size | needs sizes | unsupported derive |
| `BTreeMap<u8, Value>` | needs size | needs sizes | unsupported derive |

For the last two rows, adding PartialEq prevents the checker from reaching
the size request. In `compiler/proving/statements/src/data/recursion.rt`,
`note_recursion` can mark a recursive type unseen when it lacks a supported
representation. In `data/derived.rt`, `can_derive` rejects unseen types.
The representation in `data/rings.rt` supports list, option and pair
copies. Check the representation before changing termination tactics.
