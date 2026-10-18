package com.mosman.zhuki

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class MainActivity : AppCompatActivity() {

    private val tabTitles = arrayOf("Регистрация", "Правила", "Авторы", "Настройки", "Игра", "Рекорды")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val viewPager = findViewById<ViewPager2>(R.id.viewPager)
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)

        viewPager.offscreenPageLimit = tabTitles.size - 1

        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount() = tabTitles.size
            override fun createFragment(position: Int) = when (position) {
                0 -> RegistrationFragment()
                1 -> RulesFragment()
                2 -> AuthorsFragment()
                3 -> SettingsFragment()
                4 -> GameFragment()
                else -> RecordsFragment()
            }
        }

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = tabTitles[position]
        }.attach()
    }

    fun openTab(position: Int) {
        findViewById<ViewPager2>(R.id.viewPager).currentItem = position
    }
}