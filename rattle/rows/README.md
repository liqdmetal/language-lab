# Spreadsheet range compatibility test

This directory is self-contained. All files in this example may be used
under the Apache License, Version 2.0 (see [LICENSE-APACHE](LICENSE-APACHE))
or under Language Lab's MIT license, at your option.

With Rattle Foundation Preview 4 on Linux x86-64, run from this directory

```sh
cargo-rattle prove
./target/prove/bin/rows
```

The proved program exits with 0. The contract uses mathematical addition.
The implementation checks the start before subtracting it from the upper
bound, so even the maximum u32 input cannot cause overflow.

To test the checker, change only `count <= 1048577 - first` to
`count < 1048577 - first`. The proof should fail for the last single row
(first 1048576, count 1).
