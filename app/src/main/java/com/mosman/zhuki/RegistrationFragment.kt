package com.mosman.zhuki

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.fragment.app.Fragment
import java.util.Calendar
import android.widget.AdapterView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

data class Player(
    val fullName: String,
    val gender: String,
    val course: String,
    val difficulty: Int,
    val birthDate: String,
    val zodiac: String
)

class RegistrationFragment : Fragment(R.layout.fragment_registration) {

    private lateinit var dao: AppDao
    private var players: List<PlayerEntity> = emptyList()
    private var selectedId = 0

    private var birthDay = 1
    private var birthMonth = 1
    private var birthYear = 2000

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val editFullName = view.findViewById<EditText>(R.id.editFullName)
        val radioGroupGender = view.findViewById<RadioGroup>(R.id.radioGroupGender)
        val spinnerCourse = view.findViewById<Spinner>(R.id.spinnerCourse)
        val seekBar = view.findViewById<SeekBar>(R.id.seekBarDifficulty)
        val difficultyLabel = view.findViewById<TextView>(R.id.textDifficultyLabel)
        val calendar = view.findViewById<CalendarView>(R.id.calendarBirth)
        val imageZodiac = view.findViewById<ImageView>(R.id.imageZodiac)
        val buttonSubmit = view.findViewById<Button>(R.id.buttonSubmit)
        val textResult = view.findViewById<TextView>(R.id.textResult)

        dao = AppDatabase.get(requireContext()).dao()
        val spinnerPlayer = view.findViewById<Spinner>(R.id.spinnerPlayer)

        viewLifecycleOwner.lifecycleScope.launch {
            dao.allPlayers().collect { list ->
                players = list
                val names = mutableListOf("Новый игрок…")
                names += list.map { it.fullName }
                spinnerPlayer.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, names)
                val idx = list.indexOfFirst { it.id == selectedId }
                spinnerPlayer.setSelection(if (idx >= 0) idx + 1 else 0)
                if (idx >= 0) spinnerPlayer.setSelection(idx)
            }
        }

        spinnerPlayer.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (position == 0) { selectedId = 0; return }
                val p = players[position - 1]
                selectedId = p.id
                Session.currentPlayer = p
                prefill(p)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val courses = arrayOf("1 курс", "2 курс", "3 курс", "4 курс", "5 курс", "6 курс")
        spinnerCourse.adapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, courses)

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                difficultyLabel.text = "Уровень сложности: ${progress + 1}"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        val now = Calendar.getInstance()
        birthDay = now.get(Calendar.DAY_OF_MONTH)
        birthMonth = now.get(Calendar.MONTH) + 1
        birthYear = now.get(Calendar.YEAR)

        calendar.setOnDateChangeListener { _, year, month, dayOfMonth ->
            birthYear = year
            birthMonth = month + 1
            birthDay = dayOfMonth
        }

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

            viewLifecycleOwner.lifecycleScope.launch {
                val entity = PlayerEntity(
                    id = selectedId,
                    fullName = player.fullName, gender = player.gender, course = player.course,
                    difficulty = player.difficulty, birthDate = player.birthDate, zodiac = player.zodiac
                )
                if (selectedId == 0) {
                    val id = dao.insertPlayer(entity).toInt()
                    Session.currentPlayer = entity.copy(id = id)
                    selectedId = id
                } else {
                    dao.updatePlayer(entity)
                    Session.currentPlayer = entity
                }
            }

            textResult.text = """
                ФИО: ${player.fullName}
                Пол: ${player.gender}
                Курс: ${player.course}
                Сложность: ${player.difficulty}
                Дата рождения: ${player.birthDate}
                Знак зодиака: ${player.zodiac}
                Игрок сохранён в базе ✅
            """.trimIndent()
        }
    }

    private fun prefill(p: PlayerEntity) {
        val v = requireView()
        v.findViewById<EditText>(R.id.editFullName).setText(p.fullName)
        v.findViewById<RadioGroup>(R.id.radioGroupGender)
            .check(if (p.gender == "Мужской") R.id.radioMale else R.id.radioFemale)
        val courseSpinner = v.findViewById<Spinner>(R.id.spinnerCourse)
        for (i in 0 until courseSpinner.adapter.count)
            if (courseSpinner.adapter.getItem(i) == p.course) courseSpinner.setSelection(i)
        v.findViewById<SeekBar>(R.id.seekBarDifficulty).progress = p.difficulty - 1
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(p.birthDate)?.time?.let {
            v.findViewById<CalendarView>(R.id.calendarBirth).setDate(it, true, true)
        }
    }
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

    private fun zodiacDrawable(name: String): Int {
        val res = resources.getIdentifier(name, "drawable", requireContext().packageName)
        return if (res != 0) res else R.mipmap.ic_launcher
    }
}