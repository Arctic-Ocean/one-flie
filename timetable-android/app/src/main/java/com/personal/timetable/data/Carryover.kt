package com.personal.timetable.data

import com.personal.timetable.domain.DayItem
import java.time.LocalDate

/** 미완료 할 일 하나를 어떻게 처리할지 */
sealed interface CarryChoice {
    data object Today : CarryChoice
    data class OnDate(val date: LocalDate) : CarryChoice
    /** 한 번만 하는 일정은 삭제, 반복 일정은 그 회차만 건너뜀 */
    data object Drop : CarryChoice
}

class Carryover(private val repo: TodoRepository, private val settings: SettingsRepository) {

    /**
     * 오늘 아직 확인하지 않았다면 어제 못 끝낸 일정을 돌려줍니다.
     * 설정이 "자동으로 오늘로"·"그대로 두기"면 여기서 바로 처리하고 빈 목록을 돌려줍니다.
     */
    suspend fun pending(today: LocalDate = LocalDate.now()): List<DayItem> {
        val s = settings.current()
        val last = s.lastCarryoverCheck
        if (last != null && !last.isBefore(today)) return emptyList()
        val undone = repo.loadDay(today.minusDays(1)).filter { !it.done }
        if (undone.isEmpty() || s.carryover == CarryoverPolicy.KEEP) {
            settings.setLastCarryoverCheck(today)
            return emptyList()
        }
        if (s.carryover == CarryoverPolicy.AUTO_TODAY) {
            undone.forEach { repo.moveOccurrence(it.id, today) }
            settings.setLastCarryoverCheck(today)
            return emptyList()
        }
        return undone
    }

    suspend fun resolve(choices: Map<DayItem, CarryChoice>, today: LocalDate = LocalDate.now()) {
        choices.forEach { (item, choice) ->
            when (choice) {
                CarryChoice.Today -> repo.moveOccurrence(item.id, today)
                is CarryChoice.OnDate -> repo.moveOccurrence(item.id, choice.date)
                CarryChoice.Drop -> if (item.todo.repeatType == RepeatType.NONE) repo.delete(item.id)
            }
        }
        settings.setLastCarryoverCheck(today)
    }
}
