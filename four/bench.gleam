@external(javascript, "./out.mjs", "emit")
fn emit(x: Int) -> Nil

fn rows(r: Int, w: Int, h: Int, a: Int, b: Int, best: Int) -> Int {
  case r < 0 {
    True -> best
    False -> {
      let count = r*a + { { 1223-r*h } / w }*b
      rows(r-1,w,h,a,b,case count > best { True -> count False -> best })
    }
  }
}
fn nest(i: Int, acc: Int) -> Int {
  case i == 2000000 {
    True -> acc
    False -> {
      let w = 31 + i % 477
      let h = 23 + i % 359
      nest(i+1,acc+rows(1223/h,w,h,2443/w,2443/h,0))
    }
  }
}
fn meter(i: Int,total: Int,idle: Int,peak: Int,at: Int,last: Int,gaps: Int) -> Int {
  case i == 40000000 {
    True -> total + idle + peak + at + gaps
    False -> {
      let t = { i+i/97 }*900
      let wh = { i*37+i/11 }%997
      let miss = case i > 0 { True -> gaps + { t-last }/900-1 False -> gaps }
      let new_idle = case i%7 == 0 { True -> idle+wh False -> idle }
      case wh > peak {
        True -> meter(i+1,total+wh,new_idle,wh,t,t,miss)
        False -> meter(i+1,total+wh,new_idle,peak,at,t,miss)
      }
    }
  }
}
pub fn main() { emit(CASE) }
