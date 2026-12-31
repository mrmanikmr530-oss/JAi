package com.jarvis.assistant.live

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Builds Gemini Live functionDeclarations for all 16 screen and direct phone-control tools.
 */
object ToolDeclarations {

    fun buildFunctionDeclarations(): JsonArray {
        return JsonArray().apply {
            add(decl("inspect_screen", "Inspect labeled interactive elements on the current screen."))

            add(
                decl(
                    "tap",
                    "Tap or long-press an element from the latest inspect_screen list.",
                    props = mapOf(
                        "number" to prop("integer", "1-based element number from inspect_screen"),
                        "label" to prop("string", "Exact element label from inspect_screen"),
                        "mode" to prop("string", "tap or long_press", listOf("tap", "long_press")),
                        "user_confirmed" to prop("boolean", "True only after user confirms a risky action")
                    ),
                    required = listOf("number", "label")
                )
            )

            add(
                decl(
                    "type_text",
                    "Type text into an editable field from the latest inspect_screen list.",
                    props = mapOf(
                        "number" to prop("integer", "1-based element number"),
                        "label" to prop("string", "Exact element label"),
                        "text" to prop("string", "Text to type"),
                        "submit" to prop("boolean", "Whether to submit/enter after typing"),
                        "clear_first" to prop("boolean", "Whether to clear existing text first")
                    ),
                    required = listOf("number", "label", "text")
                )
            )

            add(
                decl(
                    "scroll",
                    "Scroll the current screen.",
                    props = mapOf(
                        "direction" to prop("string", "Scroll direction", listOf("down", "up", "left", "right")),
                        "amount" to prop("string", "step or page", listOf("step", "page"))
                    ),
                    required = listOf("direction")
                )
            )

            add(
                decl(
                    "press_key",
                    "Press a global navigation or IME key.",
                    props = mapOf(
                        "key" to prop("string", "Key name", listOf("back", "home", "recents", "notifications", "enter"))
                    ),
                    required = listOf("key")
                )
            )

            add(
                decl(
                    "wait",
                    "Wait briefly for a loading screen to settle and inspect it again.",
                    props = mapOf(
                        "ms" to prop("integer", "Milliseconds to wait (200..2500)")
                    ),
                    required = listOf("ms")
                )
            )

            add(
                decl(
                    "open_app",
                    "Launch an installed app by name.",
                    props = mapOf("app_name" to prop("string", "Display name of the app")),
                    required = listOf("app_name")
                )
            )

            add(
                decl(
                    "open_url",
                    "Open a web URL directly in the browser or target app.",
                    props = mapOf("url" to prop("string", "HTTP or HTTPS URL")),
                    required = listOf("url")
                )
            )

            add(
                decl(
                    "media_control",
                    "Control active media playback.",
                    props = mapOf(
                        "action" to prop(
                            "string",
                            "Media action",
                            listOf("play", "pause", "play_pause", "next", "previous", "stop")
                        )
                    ),
                    required = listOf("action")
                )
            )

            add(
                decl(
                    "set_volume",
                    "Set or adjust media volume.",
                    props = mapOf(
                        "percent" to prop("integer", "Target volume 0..100"),
                        "direction" to prop("string", "up, down, mute, or unmute")
                    )
                )
            )

            add(
                decl(
                    "set_flashlight",
                    "Turn the device flashlight on or off.",
                    props = mapOf("on" to prop("boolean", "True for on, false for off")),
                    required = listOf("on")
                )
            )

            add(
                decl(
                    "set_alarm",
                    "Set an alarm using the clock app.",
                    props = mapOf(
                        "hour" to prop("integer", "Hour 0..23"),
                        "minute" to prop("integer", "Minute 0..59"),
                        "label" to prop("string", "Optional alarm label")
                    ),
                    required = listOf("hour", "minute")
                )
            )

            add(
                decl(
                    "set_timer",
                    "Start a countdown timer.",
                    props = mapOf(
                        "seconds" to prop("integer", "Duration in seconds"),
                        "label" to prop("string", "Optional timer label")
                    ),
                    required = listOf("seconds")
                )
            )

            add(
                decl(
                    "call_contact",
                    "Call a contact by name or phone number.",
                    props = mapOf(
                        "name" to prop("string", "Contact name or phone number"),
                        "user_confirmed" to prop("boolean", "True after user confirms an uncalled contact")
                    ),
                    required = listOf("name")
                )
            )

            add(
                decl(
                    "set_voice",
                    "Switch Jarvis's voice to one of the 8 built-in voices.",
                    props = mapOf(
                        "name" to prop(
                            "string",
                            "Voice name",
                            listOf("Aoede", "Charon", "Kore", "Fenrir", "Puck", "Leda", "Orus", "Zephyr")
                        )
                    ),
                    required = listOf("name")
                )
            )


            add(
                decl(
                    "save_memory",
                    "Save a fact, note, task, preference, person, or routine into the user's 3D Neural Memory brain (Documents/Jarvis/memories.json).",
                    props = mapOf(
                        "text" to prop("string", "The exact fact or note to remember"),
                        "category" to prop(
                            "string",
                            "Memory category",
                            enumValues = listOf("Projects", "Preferences", "People", "Pinned", "Routines")
                        )
                    ),
                    required = listOf("text")
                )
            )

            add(
                decl(
                    "search_memory",
                    "Search the user's saved Neural Memory brain (Documents/Jarvis/memories.json).",
                    props = mapOf(
                        "query" to prop("string", "Keyword to search for; leave empty to list recent memories")
                    )
                )
            )

            add(
                decl(
                    "save_html_file",
                    "Save a complete single-file HTML document (with inline CSS and JavaScript) into Documents/Jarvis/Html/<filename>.html using the exact name requested by the user.",
                    props = mapOf(
                        "filename" to prop("string", "Desired filename (without or with .html extension)"),
                        "html_content" to prop("string", "Full complete single-file HTML code including <!DOCTYPE html>")
                    ),
                    required = listOf("filename", "html_content")
                )
            )

            add(
                decl(
                    "delegate_to_agent",
                    "Delegate a task to a specialist sub-agent inside Agent Town (atlas=web/browser/research, nova=code/apk/html, aria=files/storage, echo=notes/messages, sentinel=system/security, vega=data/vision, auto=let Boss choose). ALWAYS call this when the user asks you to give/assign a task to an agent.",
                    props = mapOf(
                        "agent" to prop("string", "Target agent name", listOf("auto", "atlas", "nova", "aria", "echo", "sentinel", "vega")),
                        "task" to prop("string", "Clear description of the task to assign")
                    ),
                    required = listOf("task")
                )
            )

            add(
                decl(
                    "open_ai_browser",
                    "Open the app's own built-in AI Browser screen (not external Chrome) to view a URL or search the web. Downloads from this browser automatically save into Documents/Jarvis/Downloads inside the AI File Manager.",
                    props = mapOf(
                        "url" to prop("string", "Full http/https URL to open (optional if query is provided)"),
                        "query" to prop("string", "Search query to open in Google inside the built-in AI Browser")
                    )
                )
            )

            add(
                decl(
                    "create_ai_file",
                    "Create or save a text/code/markdown/html/json file directly inside the AI File Manager (Documents/Jarvis/<folder>/<filename>).",
                    props = mapOf(
                        "folder" to prop("string", "Target subfolder inside Documents/Jarvis", listOf("Projects", "Downloads", "Html", "Notes", "AgentLogs", "Exports")),
                        "filename" to prop("string", "File name with extension, e.g. report.txt"),
                        "content" to prop("string", "Full content to write into the file")
                    ),
                    required = listOf("filename", "content")
                )
            )

            add(
                decl(
                    "list_ai_files",
                    "List all folders and files inside the AI File Manager workspace (Documents/Jarvis/)."
                )
            )

            add(
                decl(
                    "task_done",
                    "Mark the multi-step phone task complete and reset the step budget.",
                    props = mapOf("summary" to prop("string", "Short plain-English summary")),
                    required = listOf("summary")
                )
            )
        }
    }

    private fun decl(
        name: String,
        description: String,
        props: Map<String, JsonObject> = emptyMap(),
        required: List<String> = emptyList()
    ): JsonObject {
        return JsonObject().apply {
            addProperty("name", name)
            addProperty("description", description)
            if (props.isNotEmpty()) {
                val params = JsonObject().apply {
                    addProperty("type", "object")
                    val propObj = JsonObject()
                    for ((k, v) in props) propObj.add(k, v)
                    add("properties", propObj)
                    if (required.isNotEmpty()) {
                        val reqArr = JsonArray()
                        required.forEach { reqArr.add(it) }
                        add("required", reqArr)
                    }
                }
                add("parameters", params)
            }
        }
    }

    private fun prop(
        type: String,
        description: String,
        enumValues: List<String>? = null
    ): JsonObject {
        return JsonObject().apply {
            addProperty("type", type)
            addProperty("description", description)
            if (!enumValues.isNullOrEmpty()) {
                val arr = JsonArray()
                enumValues.forEach { arr.add(it) }
                add("enum", arr)
            }
        }
    }
}
