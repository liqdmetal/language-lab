fn nest() -> Int64 {
  let mut acc = 0L
  for i in 0L..<2000000L {
    let w = 31L + i % 477L
    let h = 23L + i % 359L
    let a = 2443L / w
    let b = 2443L / h
    let mut best = 0L
    for r in 0L..<(1223L / h + 1L) {
      let count = r*a + ((1223L-r*h)/w)*b
      if count > best { best = count }
    }
    acc += best
  }
  acc
}

fn meter() -> Int64 {
  let mut total = 0L
  let mut idle = 0L
  let mut peak = 0L
  let mut at = 0L
  let mut last = 0L
  let mut gaps = 0L
  for i in 0L..<40000000L {
    let t = (i+i/97L)*900L
    let wh = (i*37L+i/11L)%997L
    if i > 0L { gaps += (t-last)/900L-1L }
    last = t
    if wh > peak { peak = wh; at = t }
    if i%7L == 0L { idle += wh }
    total += wh
  }
  total + idle + peak + at + gaps
}
fn main { println(CASE()) }
