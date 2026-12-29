def nest() -> Int:
    var acc = 0
    for i in range(2000000):
        var w = 31 + i % 477
        var h = 23 + i % 359
        var a = 2443 // w
        var b = 2443 // h
        var best = 0
        for r in range(1223 // h + 1):
            best = max(best, r*a + ((1223-r*h)//w)*b)
        acc += best
    return acc

def meter() -> Int:
    var total = 0
    var idle = 0
    var peak = 0
    var at = 0
    var last = 0
    var gaps = 0
    for i in range(40000000):
        var t = (i + i//97)*900
        var wh = (i*37 + i//11) % 997
        if i > 0:
            gaps += (t-last)//900 - 1
        last = t
        if wh > peak:
            peak = wh
            at = t
        if i%7 == 0:
            idle += wh
        total += wh
    return total + idle + peak + at + gaps

def replay() -> Int:
    var score = 0
    for i in range(1000000):
        var first = 64
        var wrong = 0
        for j in range(64):
            var reference = (i*31+j*17)%65521
            var cand = reference + Int((i*13+j*37)%101 == 0)
            if reference != cand:
                first = min(first,j)
                wrong += 1
        score += first*65 + wrong
    return score

def main():
    print(CASE())
