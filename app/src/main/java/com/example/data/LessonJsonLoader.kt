package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LessonJsonLoader(private val context: Context) {

    fun loadLessons(): List<Lesson> {
        val raw = context.assets.open("lessons.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        return parseLessonsJson(raw)
    }

    companion object {
        fun parseLessonsJson(jsonText: String): List<Lesson> {
            val root = JSONObject(jsonText)
            val lessonsArray = root.getJSONArray("lessons")
            return buildList {
                for (i in 0 until lessonsArray.length()) {
                    val obj = lessonsArray.getJSONObject(i)
                    val lessonId = obj.getString("id")
                    val questions = parseQuestions(lessonId, obj.getJSONArray("questions"))
                    add(
                        Lesson(
                            id = lessonId,
                            order = obj.getInt("order"),
                            titleHi = obj.getString("titleHi"),
                            titleEn = obj.getString("titleEn"),
                            descriptionHi = obj.getString("descriptionHi"),
                            iconKey = obj.optString("iconKey", "wave"),
                            xpReward = obj.optInt("xpReward", 50),
                            questions = questions,
                        )
                    )
                }
            }.sortedBy { it.order }
        }

        private fun parseQuestions(lessonId: String, array: JSONArray): List<Question> =
            buildList {
                for (i in 0 until array.length()) {
                    val q = array.getJSONObject(i)
                    val options = q.optJSONArray("options")?.toStringList().orEmpty()
                    val accepted = q.optJSONArray("acceptedAnswers")?.toStringList().orEmpty()
                    val pairs = q.optJSONArray("pairs")?.let { pairArr ->
                        buildList {
                            for (j in 0 until pairArr.length()) {
                                val p = pairArr.getJSONObject(j)
                                add(MatchPair(hi = p.getString("hi"), en = p.getString("en")))
                            }
                        }
                    }.orEmpty()
                    add(
                        Question(
                            id = q.getString("id"),
                            lessonId = lessonId,
                            type = QuestionType.fromJson(q.getString("type")),
                            promptHi = q.getString("promptHi"),
                            sentenceTemplate = q.optString("sentenceTemplate").takeIf { it.isNotBlank() },
                            speechText = q.optString("speechText").takeIf { it.isNotBlank() },
                            options = options,
                            answer = q.optString("answer", ""),
                            acceptedAnswers = accepted,
                            pairs = pairs,
                            hintHi = q.optString("hintHi").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }

        private fun JSONArray.toStringList(): List<String> = buildList {
            for (i in 0 until length()) {
                add(getString(i))
            }
        }
    }
}
