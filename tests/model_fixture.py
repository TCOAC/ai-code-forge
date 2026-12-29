"""Loopback-only OpenAI protocol fixture for the application smoke test."""

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import time

FILES = {
    "package.json": json.dumps(
        {
            "name": "smoke-vue",
            "private": True,
            "type": "module",
            "scripts": {"build": "vite build --base=./"},
            "dependencies": {"vite": "7.0.4", "vue": "3.5.17"},
        }
    ),
    "index.html": '<div id="app">forge-vue</div><script type="module" src="/main.js"></script>',
    "main.js": "import {createApp,h} from 'vue'; createApp({render:()=>h('main','forge-vue')}).mount('#app')",
}


class Fixture(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != "/v1/chat/completions":
            return self.send_error(404)
        req = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        history = req["messages"]
        prompt = next(m["content"] for m in reversed(history) if m["role"] == "user")
        prompt = prompt.splitlines()[0]
        mode = (
            "MULTI_FILE"
            if "MULTI_FILE" in prompt
            else "VUE_PROJECT"
            if "VUE_PROJECT" in prompt
            else "HTML"
        )
        streaming = req.get("stream", False)
        payload = dict(
            id="chatcmpl-test",
            created=int(time.time()),
            model=req["model"],
            object="chat.completion.chunk" if streaming else "chat.completion",
        )
        print(mode, "stream" if streaming else "route", len(history), flush=True)
        self.send_response(200)
        self.send_header(
            "Content-Type", "text/event-stream" if streaming else "application/json"
        )
        self.end_headers()
        if not streaming:
            choice = dict(
                index=0,
                message=dict(role="assistant", content=mode),
                finish_reason="stop",
            )
            self.wfile.write(json.dumps(dict(payload, choices=[choice])).encode())
            return

        def chunk(delta, finish=None):
            choice = dict(index=0, delta=delta, finish_reason=finish)
            self.wfile.write(
                (
                    "data: " + json.dumps(dict(payload, choices=[choice])) + "\n\n"
                ).encode()
            )
            self.wfile.flush()

        chunk({"role": "assistant"})
        if req.get("tools") and not any(m["role"] == "tool" for m in history):
            for index, (name, content) in enumerate(FILES.items()):
                args = json.dumps(dict(relativeFilePath=name, content=content))
                chunk(
                    {
                        "tool_calls": [
                            dict(
                                index=index,
                                id=f"call_{index}",
                                type="function",
                                function=dict(name="writeFile", arguments=args),
                            )
                        ]
                    }
                )
            chunk({}, "tool_calls")
        else:
            marker = "forge-updated" if "revision" in prompt else "forge-page"
            code = "```html\n<!doctype html><main>" + marker + "</main>\n```"
            if mode == "MULTI_FILE":
                code += "\n```css\nmain{color:navy}\n```\n```javascript\nconsole.log('ok')\n```"
            if req.get("tools"):
                code = "Vue files ready"
            for i in range(0, len(code), 32):
                chunk(dict(content=code[i : i + 32]))
            chunk({}, "stop")
        # A final usage-only event, as returned by OpenAI-compatible streaming models.
        usage = dict(prompt_tokens=8, completion_tokens=4, total_tokens=12)
        self.wfile.write(("data: " + json.dumps(dict(payload, choices=[], usage=usage)) + "\n\n").encode())
        self.wfile.write(b"data: [DONE]\n\n")


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 18124), Fixture).serve_forever()
