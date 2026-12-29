def valid(first: int, count: int) -> int {
    if first < 1 or count < 1 or first > 1048576 { return 0; }
    if count > 1048577 - first { return 0; }
    return 1;
}
