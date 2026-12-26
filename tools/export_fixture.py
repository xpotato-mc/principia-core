"""Pipe JSON from xpotato-mc/design materials/validate.py to stdout as test TSV."""
import json
import sys

data = json.load(sys.stdin)
if (data["format"], data["schema_version"], data["purpose"]) != ("resolved-0.1", "0.1.0", "test"):
    raise ValueError("expected resolved test fixture v0.1")
print("test-v1", data["revision"], sep="\t")
for spec, entry in sorted(data["specs"].items()):
    for key, value in sorted(entry["values"].items()):
        if value.get("kind") != "fixture":
            raise ValueError("only numeric fixture rows are supported")
        print(spec, entry["material"], key, value["value"], value["unit"],
              value["condition"], value["source"], sep="\t")
