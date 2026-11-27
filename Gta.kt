package com.sohelbr.myapp

import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** one City Life mission */
class GtaMission(val type: Int, val title: String, val goal: Int, val reward: Int, val tx: Float = 0f, val tz: Float = 0f) {
    var progress = 0

    companion object {
        const val DRIVE = 0    // get into any vehicle
        const val GOTO = 1     // reach the gold beam
        const val KILL = 2     // kill gang members (the ones that shoot at you)
        const val WANTED = 3   // reach N stars
        const val ESCAPE = 4   // lose the cops (wanted level back to 0)
    }
}

/** state of the GTA style "City Life" mode: cash, wanted level and the mission chain. No drawing here. */
class GtaState {
    var cash = 0
    var wanted = 0
    var sinceCrime = 0f
    var copT = 0f
    var civT = 0f
    var done = 0
    var mission: GtaMission? = null
    var escapeArmed = false

    fun reset() {
        cash = 0
        wanted = 0
        sinceCrime = 0f
        copT = 0f
        civT = 0f
        done = 0
        mission = null
        escapeArmed = false
    }

    /** a crime was committed: raise the wanted level */
    fun crime(stars: Int) {
        wanted = minOf(5, wanted + stars)
        sinceCrime = 0f
    }

    private fun pickTown(towns: List<MapTown>, px: Float, pz: Float, rnd: Random): MapTown? {
        if (towns.isEmpty()) return null
        var best: MapTown? = null
        var tries = 0
        while (tries < 12) {
            tries++
            val t = towns[rnd.nextInt(towns.size)]
            val dx = t.x - px
            val dz = t.z - pz
            val d = sqrt(dx * dx + dz * dz)
            best = t
            if (d > 200f && d < 900f) break
        }
        return best
    }

    private fun next(towns: List<MapTown>, px: Float, pz: Float, rnd: Random): GtaMission {
        val seq = intArrayOf(GtaMission.DRIVE, GtaMission.GOTO, GtaMission.KILL, GtaMission.WANTED, GtaMission.ESCAPE)
        val cyc = intArrayOf(GtaMission.GOTO, GtaMission.KILL, GtaMission.GOTO, GtaMission.WANTED, GtaMission.ESCAPE)
        val type = if (done < 5) seq[done] else cyc[(done - 5) % 5]
        val lvl = done / 5
        return when (type) {
            GtaMission.DRIVE -> GtaMission(type, "Steal a car: walk to any vehicle and tap DRIVE", 1, 200)
            GtaMission.GOTO -> {
                val t = pickTown(towns, px, pz, rnd)
                if (t == null) GtaMission(type, "Drive around the city", 1, 100, px, pz)
                else {
                    val dx = t.x - px
                    val dz = t.z - pz
                    val reward = 300 + (sqrt(dx * dx + dz * dz) * 0.5f).toInt() + lvl * 100
                    GtaMission(type, "Go to " + t.name, 1, reward, t.x, t.z)
                }
            }
            GtaMission.KILL -> {
                val n = 3 + lvl * 2
                GtaMission(type, "Take out $n gang members (they shoot at you first)", n, 400 + n * 80)
            }
            GtaMission.WANTED -> {
                val s = minOf(4, 2 + lvl)
                GtaMission(type, "Cause trouble: reach $s stars", s, 300 + s * 100)
            }
            else -> GtaMission(type, "Lose the cops", 1, 700 + lvl * 150)
        }
    }

    /** returns a message when the current mission was just completed */
    fun tickMission(px: Float, pz: Float, driving: Boolean, towns: List<MapTown>, rnd: Random): String? {
        var m = mission
        if (m == null) {
            m = next(towns, px, pz, rnd)
            mission = m
            escapeArmed = false
        }
        when (m.type) {
            GtaMission.DRIVE -> if (driving) m.progress = m.goal
            GtaMission.GOTO -> {
                val dx = m.tx - px
                val dz = m.tz - pz
                if (dx * dx + dz * dz < 30f * 30f) m.progress = m.goal
            }
            GtaMission.WANTED -> if (wanted >= m.goal) m.progress = m.goal
            GtaMission.ESCAPE -> {
                if (wanted > 0) escapeArmed = true
                if (escapeArmed && wanted == 0) m.progress = m.goal
            }
        }
        if (m.progress >= m.goal) {
            cash += m.reward
            done++
            mission = null
            return "MISSION PASSED  +$" + m.reward
        }
        return null
    }

    /** distance and direction text for the HUD; yaw is the camera heading in degrees */
    fun compass(px: Float, pz: Float, yaw: Float, tx: Float, tz: Float): String {
        val dx = tx - px
        val dz = tz - pz
        val d = sqrt(dx * dx + dz * dz).toInt()
        val head = atan2(-dx, -dz) * 57.29578f
        val rel = ((head - yaw) % 360f + 540f) % 360f - 180f
        val dir = if (abs(rel) < 25f) "AHEAD" else if (abs(rel) > 155f) "BEHIND" else if (rel < 0f) "RIGHT >>" else "<< LEFT"
        return "" + d + "m  " + dir
    }
}
