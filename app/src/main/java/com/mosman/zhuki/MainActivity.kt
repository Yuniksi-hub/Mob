package com.mosman.zhuki

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

data class Player(
    val fullName: String,
    val gender: String,
    val course: String,
    val difficulty: Int,
    val birthDate: String,
    val zodiac: String
)

class MainActivity : AppCompatActivity() {

    private var birthDay = 1
    private var birthMonth = 1
    private var birthYear = 2000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val editFullName = findViewById<EditText>(R.id.editFullName)
        val radioGroupGender = findViewById<RadioGroup>(R.id.radioGroupGender)
        val spinnerCourse = findViewById<Spinner>(R.id.spinnerCourse)
        val seekBar = findViewById<SeekBar>(R.id.seekBarDifficulty)
        val difficultyLabel = findViewById<TextView>(R.id.textDifficultyLabel)
        val calendar = findViewById<CalendarView>(R.id.calendarBirth)
        val imageZodiac = findViewById<ImageView>(R.id.imageZodiac)
        val buttonSubmit = findViewById<Button>(R.id.buttonSubmit)
        val textResult = findViewById<TextView>(R.id.textResult)

        // Список курсов
        val courses = arrayOf("1 курс", "2 курс", "3 курс", "4 курс", "5 курс", "6 курс")
        spinnerCourse.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, courses)

        // Сложность игры
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                difficultyLabel.text = "Уровень сложности: ${progress + 1}"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        // Дата (нач. сегодня)
        val now = Calendar.getInstance()
        birthDay = now.get(Calendar.DAY_OF_MONTH)
        birthMonth = now.get(Calendar.MONTH) + 1
        birthYear = now.get(Calendar.YEAR)

        calendar.setOnDateChangeListener { _, year, month, dayOfMonth ->
            birthYear = year
            birthMonth = month + 1
            birthDay = dayOfMonth
        }

        // Кнопка, собирающая и выодит данные
        buttonSubmit.setOnClickListener {
            val fullName = editFullName.text.toString().trim()
            if (fullName.isEmpty()) {
                editFullName.error = "Введите ФИО"
                return@setOnClickListener
            }

            val gender =
                if (radioGroupGender.checkedRadioButtonId == R.id.radioMale) "Мужской"
                else "Женский"

            val (zodiacName, zodiacResName) = zodiacSign(birthDay, birthMonth)

            val player = Player(
                fullName = fullName,
                gender = gender,
                course = spinnerCourse.selectedItem.toString(),
                difficulty = seekBar.progress + 1,
                birthDate = "%02d.%02d.%04d".format(birthDay, birthMonth, birthYear),
                zodiac = zodiacName
            )

            imageZodiac.setImageResource(zodiacDrawable(zodiacResName))

            textResult.text = """
                ФИО: ${player.fullName}
                Пол: ${player.gender}
                Курс: ${player.course}
                Сложность: ${player.difficulty}
                Дата рождения: ${player.birthDate}
                Знак зодиака: ${player.zodiac}
            """.trimIndent()
        }
    }

    // Знаки зодиака по дате
    private fun zodiacSign(day: Int, month: Int): Pair<String, String> = when {
        (month == 3 && day >= 21) || (month == 4 && day <= 19) -> "Овен" to "aries"
        (month == 4 && day >= 20) || (month == 5 && day <= 20) -> "Телец" to "taurus"
        (month == 5 && day >= 21) || (month == 6 && day <= 20) -> "Близнецы" to "gemini"
        (month == 6 && day >= 21) || (month == 7 && day <= 22) -> "Рак" to "cancer"
        (month == 7 && day >= 23) || (month == 8 && day <= 22) -> "Лев" to "leo"
        (month == 8 && day >= 23) || (month == 9 && day <= 22) -> "Дева" to "virgo"
        (month == 9 && day >= 23) || (month == 10 && day <= 22) -> "Весы" to "libra"
        (month == 10 && day >= 23) || (month == 11 && day <= 21) -> "Скорпион" to "scorpio"
        (month == 11 && day >= 22) || (month == 12 && day <= 21) -> "Стрелец" to "sagittarius"
        (month == 12 && day >= 22) || (month == 1 && day <= 19) -> "Козерог" to "capricorn"
        (month == 1 && day >= 20) || (month == 2 && day <= 18) -> "Водолей" to "aquarius"
        else -> "Рыбы" to "pisces"
    }

    // Иконки знаков
    private fun zodiacDrawable(name: String): Int {
        val res = resources.getIdentifier(name, "drawable", packageName)
        return if (res != 0) res else R.mipmap.ic_launcher
    }
}