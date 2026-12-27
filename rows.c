// WebAssembly fixture for Zero's trace interpreter. The tested domain is u32.
int valid(unsigned first, unsigned count) {
    return first && count && (unsigned long long)first + count <= 1048577;
}
