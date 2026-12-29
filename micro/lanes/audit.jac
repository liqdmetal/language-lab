import json;

with entry {
    with open("results.json") as f {
        runs = json.load(f)["runs"];
    }
    for name in ["blood", "edict", "fire"] {
        completed = 0;
        for event in runs[name] {
            if event["backend"] != name { raise ValueError("wrong executor"); }
            if event["status"] == "ok" {
                if event["result"] == None or event["artifact"] == None {
                    raise ValueError("missing execution evidence");
                }
                completed += 1;
            } elif event["result"] != None {
                raise ValueError("unexpected result");
            }
        }
        print(name, completed, len(runs[name]));
    }
}
