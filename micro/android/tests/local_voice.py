"""Guard against implicit speech dispatch and manifest permission drift."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
manifest = ET.parse(root / "AndroidManifest.xml")
name = "{http://schemas.android.com/apk/res/android}name"
assert "android.permission.INTERNET" not in {
    node.get(name) for node in manifest.getroot() if node.tag.startswith("uses-permission")
}
assert {p.get(name) for p in manifest.findall("queries/package")} == {
    "org.darkdroid.voice", "app.grapheneos.speechservices"
}
assert not manifest.findall("queries/intent")
sources = {p.name: p.read_text(encoding="utf-8") for p in root.glob("*.java")}
all_code = "".join(sources.values())
assert all_code.count("ACTION_RECOGNIZE_SPEECH") == 1
assert "Intent request=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)" in sources["Wake.java"]
assert "recognizer.startListening(request)" in sources["Wake.java"]
assert 'if(review!=null)request.putExtra("org.darkdroid.voice.review",true)' in sources["Wake.java"]
assert '.putExtra("org.darkdroid.voice.refine",true)' in sources["Wake.java"]
assert "org.darkdroid.voice.keep" not in all_code
assert all_code.count("createSpeechRecognizer(") == 1
assert "createSpeechRecognizer(host,LocalVoice.MIC)" in sources["Wake.java"]
assert "setComponent(LocalVoice.MIC)" in sources["Wake.java"]
assert "Context.BIND_INCLUDE_CAPABILITIES" in sources["Wake.java"]
assert "host.unbindService(connection)" in sources["Wake.java"]
assert "createOnDeviceSpeechRecognizer" not in all_code
assert all_code.count("new TextToSpeech(") == 1
assert "}),LocalVoice.OUTPUT);" in sources["Console.java"]
assert "engines.size()==1" in sources["LocalVoice.java"]
assert "permission.INTERNET" in sources["LocalVoice.java"]
assert "com.google." not in all_code
print("Local-only voice dispatch checks passed")
