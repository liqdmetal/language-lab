# Freebuff tuning attempt, 2026-12-28 20:09 Mountain

RTX 5090 preflight showed 0% utilization and 10,414 MiB free. All three
lanes stopped before validation. No timing samples qualify for comparison
with the [original measurements](README.md).

- cuTile reported original_failed on both 2048 x 2048 x 2048 and
  64 x 12288 x 4096. Exact equality was false and maximum absolute
  difference was NaN. The process returned zero despite both failures.
  Check tile coordinates against the first run before retrying.
- TileLang reported original_failed on both shapes. The explicit sm_120
  target rejected setmaxnreg.dec and setmaxnreg.inc at assembly time.
  Retry with the sm_120a target used in Freebuff's compilation check.
- Q8 stopped before the first big screen. The wrapper could not resolve
  q8_pairs.sh through the relative stage link. No NumPy or byte comparison
  ran. The CUDA and Mojo binaries matched the original SHA-256 digests.

## Input SHA-256

    154a6594893f6bf2ae7c4218e4fa0789bd30fa2c98a6337d27df3736db11a5a1  nine-cutile-003/cutile_tune.py
    0ae722b8183d4990748e3ef6682b0da9c76fdbe9c6133d87b5c8f2b85e5ed11a  nine-tilelang-003/tilelang_tune.py
    f5cf0f79c3ca32b49137acbf19eed60ab6238f6e797de18ff08b8c01ca100a7e  nine-inference-003/run_inference.sh
    df8a1ceece61d0b7634dd01ab5a7395b2cac9a0ff4e601c3fa1adc4e4522a0f8  bench/q8_reference.py
    dc0d086a2df42622a4534993939d4dffd1ca4a558d5ed89b6ff70a580c539c98  q8/q8_cuda
    bec03402d426612b244a7f41b0b80a6bedf4bc3ec3e280fcf68e10db172ab4fc  q8/q8_mojo
    f5093aad2669699dca2e085238f05a100dc1767acf73c4efd5046a84451cd122  q8/q8_pairs.sh
