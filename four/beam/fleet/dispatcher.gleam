import gleam/list
import gleam/erlang/process

pub type Rule
pub type Job

@external(erlang, "spool", "read")
fn read(job: Job) -> #(String, String, String)

@external(erlang, "spool", "matches")
fn matches(rule: Rule, text: String) -> Bool

fn route(rules: List(Rule), text: String, i: Int) -> Int {
  case rules {
    [] -> i
    [rule, ..rest] -> case matches(rule, text) {
      True -> i
      False -> route(rest, text, i + 1)
    }
  }
}

fn dispatch(batch: List(Job), rules: List(Rule)) -> List(#(String, Int)) {
  list.map(batch, fn(job) {
    let #(id, task, body) = read(job)
    #(id, route(rules, task <> " " <> body, 0))
  })
}

pub fn run(batches: List(List(Job)), rules: List(Rule)) -> List(#(String, Int)) {
  let results = process.new_subject()
  list.each(batches, fn(batch) {
    let _ = process.spawn(fn() {
      process.send(results, dispatch(batch, rules))
    })
  })
  list.flat_map(batches, fn(_) { process.receive_forever(results) })
}
