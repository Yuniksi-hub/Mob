package com.mosman.zhuki

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.mosman.zhuki.data.CbrService
import com.mosman.zhuki.data.GoldRateRepository
import com.mosman.zhuki.data.GoldRateWorker
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val repo: GoldRateRepository by inject()
    private val cbr: CbrService by inject()

    private val tabTitles = arrayOf(
        "Регистрация", "Правила", "Авторы", "Настройки", "Игра", "Рекорды"
    )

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

        scheduleGoldRateUpdate()

        lifecycleScope.launch {
            repo.refresh(cbr)
        }
    }

    fun openTab(position: Int) {
        findViewById<ViewPager2>(R.id.viewPager).currentItem = position
    }

    private fun scheduleGoldRateUpdate() {
        val request = PeriodicWorkRequestBuilder<GoldRateWorker>(15, TimeUnit.MINUTES)
            .setInitialDelay(0, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "gold_rate_update",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}