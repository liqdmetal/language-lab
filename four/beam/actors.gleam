import gleam/erlang/process.{type Subject}

pub type Request {
  Ask(Subject(Int), Int)
  Stop
}

pub fn server(inbox: Subject(Request)) -> Nil {
  case process.receive_forever(inbox) {
    Ask(reply, n) -> {
      process.send(reply, n + 1)
      server(inbox)
    }
    Stop -> Nil
  }
}

pub fn client(inbox: Subject(Request), reply: Subject(Int), count: Int, acc: Int) -> Int {
  case count {
    0 -> acc
    _ -> {
      process.send(inbox, Ask(reply, count))
      let value = process.receive_forever(reply)
      let assert True = value == count + 1
      client(inbox, reply, count - 1, acc + value)
    }
  }
}
