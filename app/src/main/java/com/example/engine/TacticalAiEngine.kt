package com.example.engine

import com.example.model.Difficulty
import com.example.model.Formation
import com.example.model.IndividualInstruction
import com.example.model.LineGroup
import com.example.model.PositionRole
import com.example.model.TacticalBuildUp
import com.example.model.TacticalMentality
import com.example.model.TacticalPressStyle
import com.example.model.TeamTactics
import kotlin.math.*
import kotlin.random.Random

data class AiDecision(
    val moveX: Float,
    val moveY: Float,
    val sprint: Boolean,
    val kick: AiKickCommand? = null,
    val attemptTackle: Boolean = false,
    val attemptSlide: Boolean = false
)

data class AiKickCommand(
    val type: KickType,
    val targetX: Float,
    val targetY: Float,
    val power: Float,
    val finesse: Boolean = false
)

class TacticalAiEngine(private val random: Random = Random.Default) {

    private companion object {
        // Índices seguem Difficulty: Amador, Semipro, Profissional, Internacional, Lendário
        const val TEAMMATE_LEVEL = 3
        val TACKLE_CHANCE = floatArrayOf(0.015f, 0.03f, 0.055f, 0.09f, 0.14f)
        val MARK_GAP = floatArrayOf(3.4f, 2.8f, 2.2f, 1.7f, 1.3f)
        // Comportamento por nível (sem mexer em atributos)
        val REACTION = floatArrayOf(0.05f, 0.10f, 0.25f, 0.55f, 1f)      // chance por tick de decidir
        val AIM_ERROR = floatArrayOf(3.2f, 2.2f, 1.2f, 0.5f, 0f)         // erro extra de mira (m)
        val POSITION_ERROR = floatArrayOf(2.8f, 1.8f, 0.9f, 0.3f, 0f)    // erro de posicionamento (m)
        val ANTICIPATION = floatArrayOf(0.05f, 0.11f, 0.18f, 0.25f, 0.32f) // leitura da bola (s)
        val INTERCEPT_HORIZON = floatArrayOf(0.45f, 0.7f, 1.0f, 1.3f, 1.7f)
    }

    /**
     * Computes tactical targets and decisions for ALL AI players on both teams,
     * strictly preventing ball-swarming and enforcing formation discipline.
     */
    fun computeDecisions(
        players: List<SimPlayer>,
        ball: SimBall,
        homeFormation: Formation,
        awayFormation: Formation,
        homeMentality: TacticalMentality,
        awayMentality: TacticalMentality,
        homeTactics: TeamTactics = TeamTactics(),
        awayTactics: TeamTactics = TeamTactics(),
        controlledPlayerId: String?,
        humanPressing: Boolean,
        difficulty: Difficulty,
        pitchConfig: PitchConfig = PitchConfig(),
        humanSide: TeamSide = TeamSide.HOME,
        humanDoublePress: Boolean = false
    ): Map<String, AiDecision> {
        val owner = ball.ownerId?.let { id -> players.find { it.id == id } }
        val homeHasBall = owner?.side == TeamSide.HOME || (owner == null && ball.lastTouchSide == TeamSide.HOME)
        val awayHasBall = owner?.side == TeamSide.AWAY || (owner == null && ball.lastTouchSide == TeamSide.AWAY)

        // Nível de cada time: o adversário segue a dificuldade; seus companheiros são sempre espertos.
        fun levelOf(side: TeamSide) = if (side == humanSide) TEAMMATE_LEVEL else difficulty.ordinal

        fun pressersFor(side: TeamSide, teamHasBall: Boolean, tactics: TeamTactics): Set<String> {
            val human = side == humanSide
            // PRESSÃO simples: só o seu jogador vai na bola, o time segura a marcação
            if (human && humanPressing && !humanDoublePress) return emptySet()
            val first = selectPrimaryPresser(players, ball, side, controlledPlayerId, teamHasBall, pitchConfig)
            if (teamHasBall) return setOfNotNull(first)
            val ownThird = if (side == TeamSide.HOME) ball.x < 0f else ball.x > 0f
            val wantsSecond = if (human) {
                humanDoublePress
            } else {
                levelOf(side) >= 3 || (levelOf(side) == 2 && ownThird) ||
                    tactics.pressStyle in listOf(TacticalPressStyle.HIGH_PRESS, TacticalPressStyle.PRESS_AFTER_LOSS)
            }
            val second = if (wantsSecond) selectSecondaryPresser(players, ball, side, controlledPlayerId, first) else null
            return setOfNotNull(first, second)
        }

        val homePressers = pressersFor(TeamSide.HOME, homeHasBall, homeTactics)
        val awayPressers = pressersFor(TeamSide.AWAY, awayHasBall, awayTactics)

        val marks = HashMap<String, SimPlayer>()
        if (!homeHasBall) marks.putAll(assignMarks(players, ball, TeamSide.HOME, homePressers, controlledPlayerId, levelOf(TeamSide.HOME), pitchConfig))
        if (!awayHasBall) marks.putAll(assignMarks(players, ball, TeamSide.AWAY, awayPressers, controlledPlayerId, levelOf(TeamSide.AWAY), pitchConfig))

        val homeInterceptor = pickInterceptor(players, ball, TeamSide.HOME, controlledPlayerId, levelOf(TeamSide.HOME), pitchConfig)
        val awayInterceptor = pickInterceptor(players, ball, TeamSide.AWAY, controlledPlayerId, levelOf(TeamSide.AWAY), pitchConfig)
        // Nível alto: o 2º homem da pressão fecha o caminho do gol em vez de ir junto na bola
        fun coverIdFor(side: TeamSide, pressers: Set<String>) =
            if (side != humanSide && levelOf(side) >= 3) pressers.elementAtOrNull(1) else null
        val homeCover = coverIdFor(TeamSide.HOME, homePressers)
        val awayCover = coverIdFor(TeamSide.AWAY, awayPressers)

        val result = HashMap<String, AiDecision>(players.size)

        for (p in players) {
            if (p.isSentOff || p.id == controlledPlayerId) continue

            val isHome = p.side == TeamSide.HOME
            val formation = if (isHome) homeFormation else awayFormation
            val mentality = if (isHome) homeMentality else awayMentality
            val tactics = if (isHome) homeTactics else awayTactics
            val teamHasBall = if (isHome) homeHasBall else awayHasBall
            val isPresser = p.id in (if (isHome) homePressers else awayPressers)

            val decision = if (p.role == PositionRole.GK) {
                decideGoalkeeper(p, ball, players, levelOf(p.side), pitchConfig)
            } else if (owner?.id == p.id) {
                decideBallCarrier(p, ball, players, tactics, difficulty, pitchConfig, levelOf(p.side))
            } else {
                decideOutfieldOffBall(
                    player = p,
                    ball = ball,
                    players = players,
                    owner = owner,
                    formation = formation,
                    mentality = mentality,
                    tactics = tactics,
                    teamHasBall = teamHasBall,
                    isPresser = isPresser,
                    difficulty = difficulty,
                    pitchConfig = pitchConfig,
                    level = levelOf(p.side),
                    markTarget = marks[p.id],
                    intercept = (if (isHome) homeInterceptor else awayInterceptor)?.takeIf { it.first == p.id }?.second,
                    isCover = p.id == (if (isHome) homeCover else awayCover)
                )
            }
            result[p.id] = if (p.role != PositionRole.GK && !isPresser && owner?.id != p.id) {
                spread(p, decision, players, owner)
            } else decision
        }

        return result
    }

    /**
     * Reverse-engineered from Stickman Soccer 2014 Automatic Running Mode:
     * steers the human player smoothly when the user isn't touching the analog stick.
     */
    fun computeAutoAssistDecision(
        player: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        tactics: TeamTactics,
        difficulty: Difficulty,
        pitchConfig: PitchConfig
    ): AiDecision {
        return if (ball.ownerId == player.id) {
            decideBallCarrier(player, ball, players, tactics, difficulty, pitchConfig, TEAMMATE_LEVEL).copy(kick = null)
        } else {
            val interceptX = (ball.x + ball.vx * 0.16f).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
            val interceptY = (ball.y + ball.vy * 0.16f).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
            val dist = hypot(interceptX - player.x, interceptY - player.y)
            steerToTarget(player, interceptX, interceptY, sprint = dist > 3.8f, deadzone = 0.25f)
        }
    }

    private fun selectPrimaryPresser(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        controlledPlayerId: String?,
        teamHasBall: Boolean,
        pitchConfig: PitchConfig
    ): String? {
        if (teamHasBall && ball.ownerId != null) return null
        val candidates = players.filter {
            it.side == side && !it.isSentOff && it.role != PositionRole.GK && it.id != controlledPlayerId
        }
        // Prefer midfielders/forwards over CBs unless ball is deep in own box
        val thirdMark = pitchConfig.halfLength * 0.38f
        val ballInOwnThird = if (side == TeamSide.HOME) ball.x < -thirdMark else ball.x > thirdMark
        return candidates.minByOrNull { p ->
            val d = hypot(p.x - ball.x, p.y - ball.y)
            val rolePenalty = if (p.role == PositionRole.CB && !ballInOwnThird) 9.5f else 0f
            d + rolePenalty
        }?.id
    }

    private fun selectSecondaryPresser(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        controlledPlayerId: String?,
        primaryId: String?
    ): String? {
        return players.filter {
            it.side == side && !it.isSentOff && it.role != PositionRole.GK &&
                it.id != controlledPlayerId && it.id != primaryId
        }.minByOrNull { hypot(it.x - ball.x, it.y - ball.y) }?.id
    }

    /** Um único interceptador por time: o primeiro que alcança a trajetória prevista do passe. */
    private fun pickInterceptor(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        controlledPlayerId: String?,
        level: Int,
        pitchConfig: PitchConfig
    ): Pair<String, Pair<Float, Float>>? {
        if (ball.ownerId != null || ball.passInFlightFromSide == null || ball.passInFlightFromSide == side) return null
        val drag = if (ball.z < 0.1f) pitchConfig.surfaceFriction else 0.3f
        var t = 0.1f
        while (t <= INTERCEPT_HORIZON[level]) {
            val travel = (1f - exp(-drag * t)) / drag
            val bx = (ball.x + ball.vx * travel).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
            val by = (ball.y + ball.vy * travel).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
            val who = players.firstOrNull {
                it.side == side && !it.isSentOff && it.role != PositionRole.GK && it.id != controlledPlayerId &&
                    hypot(it.x - bx, it.y - by) <= 9f * t + 0.8f
            }
            if (who != null) return who.id to (bx to by)
            t += 0.1f
        }
        return null
    }

    private fun decideGoalkeeper(
        gk: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        level: Int,
        pitchConfig: PitchConfig
    ): AiDecision {
        val ownGoalX = if (gk.side == TeamSide.HOME) -pitchConfig.halfLength else pitchConfig.halfLength
        val attackDir = if (gk.side == TeamSide.HOME) 1f else -1f

        // If GK has ball, distribute cleanly to an open defender or midfielder
        if (ball.ownerId == gk.id) {
            val teammates = players.filter { it.side == gk.side && it.id != gk.id && !it.isSentOff }
            val safeTarget = teammates
                .filter { (it.x - gk.x) * attackDir > 6f }
                .maxByOrNull { t ->
                    val nearestOpp = players.filter { it.side != gk.side }.minOfOrNull { hypot(it.x - t.x, it.y - t.y) } ?: 15f
                    nearestOpp - abs(t.x - gk.x) * 0.18f
                }
            val kick = if (safeTarget != null && random.nextFloat() < 0.80f) {
                AiKickCommand(KickType.PASS, safeTarget.x + attackDir * 2.5f, safeTarget.y, 0.65f)
            } else {
                AiKickCommand(KickType.CLEARANCE, gk.x + attackDir * (pitchConfig.halfLength * 0.65f), (random.nextFloat() - 0.5f) * (pitchConfig.halfWidth * 0.6f), 0.88f)
            }
            gk.aiState = AiState.GK_POSITION
            return AiDecision(0f, 0f, false, kick)
        }

        // Check if ball is heading fast toward own goal -> dive/intercept!
        val ballHeadingToGoal = (ball.vx * attackDir < -5f) && abs(ball.x - ownGoalX) < 30f
        if (ballHeadingToGoal) {
            val timeToLine = abs((ownGoalX + attackDir * 1.4f - ball.x) / ball.vx.coerceAtLeast(-40f).let { if (abs(it) < 0.1f) -0.1f else it })
            val t = timeToLine.coerceIn(0f, 1.4f)
            // Goleiros melhores leem a curva; os fracos erram o canto
            val curve = 0.07f * ball.vx * ball.spin * t * t * (level / 4f)
            val misread = POSITION_ERROR[level] * 0.45f * sin(((ball.lastTouchPlayerId?.hashCode() ?: 0) % 997).toFloat())
            val predictedY = (ball.y + ball.vy * t + curve + misread).coerceIn(-pitchConfig.halfGoalWidth - 0.4f, pitchConfig.halfGoalWidth + 0.4f)
            val targetX = ownGoalX + attackDir * 1.5f
            gk.aiState = AiState.GK_POSITION
            gk.aiTargetX = targetX
            gk.aiTargetY = predictedY

            val dx = targetX - gk.x
            val dy = predictedY - gk.y
            val dist = hypot(dx, dy)
            if (dist > 0.6f && abs(ball.x - ownGoalX) < 16f && gk.animTimer <= 0f && abs(dy) > 1.0f) {
                gk.animState = AnimationState.GK_DIVE
                gk.animTimer = 0.42f
                // Impulso do mergulho conforme o reflexo
                val reflex = ((gk.profile.attributes.defending - 40) / 59f).coerceIn(0f, 1f)
                gk.vy += sign(dy) * (2f + reflex * 2f + level * 0.3f)
            }
            val dirX = if (dist > 0.2f) dx / dist else 0f
            val dirY = if (dist > 0.2f) dy / dist else 0f
            return AiDecision(dirX, dirY, sprint = true)
        }

        // Sweep loose ball inside own penalty box if nobody owns it and GK is closest
        val ballInOwnBox = abs(ball.y) < pitchConfig.halfPenaltyAreaWidth - 1.5f &&
            (ball.x - ownGoalX) * attackDir < pitchConfig.penaltyAreaLength - 1.2f
        if (ball.ownerId == null && ballInOwnBox) {
            val gkDist = hypot(ball.x - gk.x, ball.y - gk.y)
            val closestOutfield = players.filter { it.side == gk.side && it.role != PositionRole.GK && !it.isSentOff }
                .minOfOrNull { hypot(it.x - ball.x, it.y - ball.y) } ?: 99f
            if (gkDist <= closestOutfield + 1.5f) {
                gk.aiState = AiState.GK_SWEEP
                gk.aiTargetX = ball.x
                gk.aiTargetY = ball.y
                val dx = ball.x - gk.x
                val dy = ball.y - gk.y
                val d = hypot(dx, dy).coerceAtLeast(0.01f)
                return AiDecision(dx / d, dy / d, sprint = true)
            }
        }

        // Saída do gol no um contra um: fecha o ângulo quando não há zagueiro entre o atacante e o gol
        val carrier = ball.ownerId?.let { id -> players.find { it.id == id && it.side != gk.side } }
        if (level >= 1 && carrier != null && hypot(carrier.x - ownGoalX, carrier.y) < 19f) {
            val carrierDepth = (carrier.x - ownGoalX) * attackDir
            val covered = players.any {
                it.side == gk.side && it.role != PositionRole.GK && !it.isSentOff &&
                    (it.x - ownGoalX) * attackDir < carrierDepth && abs(it.y - carrier.y) < 4f
            }
            if (!covered) {
                val rushX = ownGoalX + (carrier.x - ownGoalX) * 0.55f
                val rushY = carrier.y * 0.55f
                gk.aiState = AiState.GK_SWEEP
                gk.aiTargetX = rushX
                gk.aiTargetY = rushY
                return steerToTarget(gk, rushX, rushY, sprint = true, deadzone = 0.3f)
            }
        }

        // Standard angle-bisecting goal positioning
        val angleToBall = atan2(ball.y, (ball.x - ownGoalX) * attackDir)
        val guardRadius = (1.8f + ((ball.x - ownGoalX) * attackDir / pitchConfig.pitchLength) * 3.4f).coerceIn(1.5f, 5.2f)
        val targetX = ownGoalX + attackDir * guardRadius
        val targetY = (sin(angleToBall) * (pitchConfig.halfGoalWidth * 0.8f)).coerceIn(-pitchConfig.halfGoalWidth + 0.4f, pitchConfig.halfGoalWidth - 0.4f)

        gk.aiState = AiState.GK_POSITION
        gk.aiTargetX = targetX
        gk.aiTargetY = targetY
        return steerToTarget(gk, targetX, targetY, sprint = false, deadzone = 0.35f)
    }

    private fun decideBallCarrier(
        carrier: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        tactics: TeamTactics,
        difficulty: Difficulty,
        pitchConfig: PitchConfig,
        level: Int
    ): AiDecision {
        val attackDir = if (carrier.side == TeamSide.HOME) 1f else -1f
        val oppGoalX = if (carrier.side == TeamSide.HOME) pitchConfig.halfLength else -pitchConfig.halfLength
        val distToGoal = hypot(oppGoalX - carrier.x, carrier.y)

        val opponents = players.filter { it.side != carrier.side && !it.isSentOff }
        val teammates = players.filter { it.side == carrier.side && it.id != carrier.id && !it.isSentOff && it.role != PositionRole.GK }
        val nearestOppDist = opponents.minOfOrNull { hypot(it.x - carrier.x, it.y - carrier.y) } ?: 25f

        // 1. Shoot if inside range with viable angle
        val shootMaxDist = pitchConfig.halfLength * 0.47f
        val inShootingRange = distToGoal < shootMaxDist && abs(carrier.y) < pitchConfig.halfWidth * 0.48f
        val reacts = random.nextFloat() < REACTION[level]
        if (reacts && inShootingRange && (distToGoal < shootMaxDist * 0.68f || random.nextFloat() < 0.22f * difficulty.reactionScale)) {
            val aimY = if (carrier.y > 0f) -(pitchConfig.halfGoalWidth * 0.66f) else (pitchConfig.halfGoalWidth * 0.66f)
            val power = (0.62f + (distToGoal / 28f) * 0.36f).coerceIn(0.6f, 0.98f)
            val aimNoise = (random.nextFloat() - 0.5f) * 2f * AIM_ERROR[level]
            val finesse = distToGoal in 12f..23f && carrier.profile.attributes.shooting >= 74
            return AiDecision(
                moveX = 0f,
                moveY = 0f,
                sprint = false,
                kick = AiKickCommand(KickType.SHOT, oppGoalX, aimY + aimNoise, power, finesse)
            )
        }

        // 2. Cross if wide in attacking final third
        val inCrossZone = (oppGoalX - carrier.x) * attackDir < pitchConfig.halfLength * 0.40f && abs(carrier.y) > pitchConfig.halfWidth * 0.48f
        val strikerInBox = teammates.any { abs(oppGoalX - it.x) < pitchConfig.penaltyAreaLength + 2f && abs(it.y) < pitchConfig.halfPenaltyAreaWidth * 0.6f }
        if (inCrossZone && strikerInBox && random.nextFloat() < 0.38f) {
            val target = teammates.firstOrNull { abs(oppGoalX - it.x) < pitchConfig.penaltyAreaLength + 2f && abs(it.y) < pitchConfig.halfPenaltyAreaWidth * 0.6f }
            if (target != null) {
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(KickType.CROSS, target.x + attackDir * 2f, target.y, 0.72f)
                )
            }
        }

        // 3. Evaluate passing / through ball driven by TeamTactics.buildUp
        val underPressure = nearestOppDist < 3.4f
        val buildUpPassRate = when (tactics.buildUp) {
            TacticalBuildUp.POSSESSION -> 0.085f
            TacticalBuildUp.FAST_COUNTER -> 0.062f
            TacticalBuildUp.LONG_BALL -> 0.055f
            TacticalBuildUp.BALANCED -> 0.045f
        }
        val wantsPass = (underPressure && reacts) || random.nextFloat() < (buildUpPassRate * difficulty.reactionScale)
        if (wantsPass) {
            val bestPassTarget = findBestPassOption(carrier, teammates, opponents, attackDir, tactics.buildUp, level)
            if (bestPassTarget != null) {
                val dist = hypot(bestPassTarget.x - carrier.x, bestPassTarget.y - carrier.y)
                val isThrough = (bestPassTarget.aiState == AiState.MAKE_RUN || tactics.buildUp == TacticalBuildUp.FAST_COUNTER) &&
                    (bestPassTarget.x - carrier.x) * attackDir > 6f
                val flight = (dist / 22f).coerceIn(0.2f, 0.9f) * (0.4f + level * 0.15f)
                val error = (random.nextFloat() - 0.5f) * 2f * AIM_ERROR[level]
                val leadX = bestPassTarget.x + bestPassTarget.vx * flight + (if (isThrough) attackDir * 4.5f else 0f)
                val leadY = bestPassTarget.y + bestPassTarget.vy * flight + error
                val power = ((dist / 32f) + 0.24f).coerceIn(0.28f, 0.92f)
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(if (isThrough) KickType.THROUGH_BALL else KickType.PASS, leadX, leadY, power)
                )
            } else if (underPressure && (carrier.x * attackDir < -15f)) {
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(KickType.CLEARANCE, carrier.x + attackDir * 35f, carrier.y * 0.5f, 0.88f)
                )
            }
        }

        // 4. Smart dribble toward open space / opponent goal avoiding nearest opponent
        val goalVecX = (oppGoalX - carrier.x)
        val goalVecY = (0f - carrier.y) * 0.45f
        val gMag = hypot(goalVecX, goalVecY).coerceAtLeast(1f)
        var steerX = goalVecX / gMag
        var steerY = goalVecY / gMag

        val closestOpp = opponents.minByOrNull { hypot(it.x - carrier.x, it.y - carrier.y) }
        if (closestOpp != null) {
            val ox = carrier.x - closestOpp.x
            val oy = carrier.y - closestOpp.y
            val od = hypot(ox, oy)
            if (od < 6.5f && od > 0.1f) {
                val weight = ((6.5f - od) / 6.5f) * 1.15f
                steerX += (ox / od) * weight
                steerY += (oy / od) * weight
            }
        }

        val sMag = hypot(steerX, steerY).coerceAtLeast(0.01f)
        return AiDecision(
            moveX = steerX / sMag,
            moveY = steerY / sMag,
            sprint = nearestOppDist > 4.5f - difficulty.ordinal * 0.5f
        )
    }

    private fun decideOutfieldOffBall(
        player: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        owner: SimPlayer?,
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics,
        teamHasBall: Boolean,
        isPresser: Boolean,
        difficulty: Difficulty,
        pitchConfig: PitchConfig,
        level: Int,
        markTarget: SimPlayer?,
        intercept: Pair<Float, Float>?,
        isCover: Boolean
    ): AiDecision {
        val attackDir = if (player.side == TeamSide.HOME) 1f else -1f
        val ownGoalX = if (player.side == TeamSide.HOME) -pitchConfig.halfLength else pitchConfig.halfLength
        val slot = formation.slots.getOrElse(player.slotIndex) { formation.slots.last() }
        val instruction = tactics.slotInstructions[player.slotIndex] ?: IndividualInstruction.DEFAULT

        // Compute dynamic tactical anchor from formation + ball shift + mentality + TeamTactics
        val ballNormX = ((ball.x / pitchConfig.halfLength) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val ballNormY = ((ball.y / pitchConfig.halfWidth) * 0.5f + 0.5f).coerceIn(0f, 1f)

        val directedBaseX = if (player.side == TeamSide.HOME) slot.baseX else (1f - slot.baseX)
        val rawBaseY = if (player.side == TeamSide.HOME) slot.baseY else (1f - slot.baseY)
        // Offensive width stretches wingers & fullbacks away from centerline when in possession
        val widthMult = if (teamHasBall) tactics.offensiveWidth else 0.92f
        val directedBaseY = (0.5f + (rawBaseY - 0.5f) * widthMult).coerceIn(0.06f, 0.94f)

        val depthBias = ((tactics.defensiveDepth - 1.0f) * 0.14f + tactics.pressStyle.pressDistBonus) * attackDir
        val xShift = (ballNormX - 0.5f) * 0.24f + mentality.lineOffset * attackDir + depthBias +
            (if (teamHasBall) 0.055f * attackDir else -0.045f * attackDir)
        val yShift = (ballNormY - 0.5f) * 0.22f

        var anchorX = ((directedBaseX + xShift).coerceIn(0.08f, 0.92f) - 0.5f) * pitchConfig.pitchLength
        var anchorY = ((directedBaseY + yShift).coerceIn(0.07f, 0.93f) - 0.5f) * pitchConfig.pitchWidth

        if (instruction == IndividualInstruction.STAY_BACK) {
            anchorX = if (player.side == TeamSide.HOME) min(anchorX, -4f) else max(anchorX, 4f)
        }

        // Respect offside line in attack!
        if (teamHasBall) {
            val oppLineX = computeOpponentSecondLastLineX(players, player.side, pitchConfig)
            if (player.side == TeamSide.HOME) {
                val maxSafeX = max(oppLineX - 0.8f, ball.x)
                anchorX = min(anchorX, maxSafeX)
            } else {
                val minSafeX = min(oppLineX + 0.8f, ball.x)
                anchorX = max(anchorX, minSafeX)
            }
        }

        // OUT OF POSSESSION
        if (!teamHasBall) {
            if (isCover && hypot(ball.x - player.x, ball.y - player.y) > 4f) {
                val gx = ownGoalX - ball.x
                val gy = -ball.y
                val gd = hypot(gx, gy).coerceAtLeast(1f)
                val coverX = ball.x + gx / gd * 4.5f
                val coverY = ball.y + gy / gd * 4.5f
                player.aiState = AiState.COVER_SPACE
                player.aiTargetX = coverX
                player.aiTargetY = coverY
                return steerToTarget(player, coverX, coverY, sprint = true, deadzone = 0.35f)
            }

            if (isPresser) {
                player.aiState = AiState.PRESS_BALL
                val interceptX = (ball.x + ball.vx * ANTICIPATION[level]).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
                val interceptY = (ball.y + ball.vy * ANTICIPATION[level]).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
                player.aiTargetX = interceptX
                player.aiTargetY = interceptY

                val distToBall = hypot(ball.x - player.x, ball.y - player.y)
                val tackleTrigger = owner != null && distToBall < 1.45f && player.tackleCooldown <= 0f &&
                    random.nextFloat() < TACKLE_CHANCE[level]
                // Carrinho só em nível alto, para não entregar pênalti à toa
                val inOwnBox = abs(player.y) <= pitchConfig.halfPenaltyAreaWidth &&
                    abs(player.x - ownGoalX) <= pitchConfig.penaltyAreaLength
                val slideTrigger = !inOwnBox && level >= 2 && owner != null && distToBall in 1.6f..1.9f &&
                    player.tackleCooldown <= 0f && random.nextFloat() < 0.004f * level

                val steer = steerToTarget(player, interceptX, interceptY, sprint = distToBall > 3.5f, deadzone = 0.2f)
                return steer.copy(attemptTackle = tackleTrigger, attemptSlide = slideTrigger)
            }

            // Pass-line interception (CGGame::StickOnUserPassline / Intercept)
            if (intercept != null) {
                player.aiState = AiState.INTERCEPT
                player.aiTargetX = intercept.first
                player.aiTargetY = intercept.second
                return steerToTarget(player, intercept.first, intercept.second, sprint = true, deadzone = 0.2f)
            }

            // Shot-blocking line protection: if opponent carrier is in shooting range, closest CB/CDM steps onto shot lane
            if (owner != null && (player.role == PositionRole.CB || player.role == PositionRole.CDM)) {
                val ownerDistGoal = hypot(ownGoalX - owner.x, owner.y)
                if (ownerDistGoal < pitchConfig.halfLength * 0.45f && hypot(player.x - owner.x, player.y - owner.y) < 12f) {
                    val blockX = owner.x + (ownGoalX - owner.x) * 0.28f
                    val blockY = owner.y * 0.75f
                    player.aiState = AiState.COVER_SPACE
                    player.aiTargetX = blockX
                    player.aiTargetY = blockY
                    return steerToTarget(player, blockX, blockY, sprint = true, deadzone = 0.35f)
                }
            }

            // Marcação individual: fica entre o adversário e o gol
            if (markTarget != null) {
                val lead = 0.08f * level
                val oppX = markTarget.x + markTarget.vx * lead
                val oppY = markTarget.y + markTarget.vy * lead
                val gx = ownGoalX - oppX
                val gy = -oppY
                val gd = hypot(gx, gy).coerceAtLeast(1f)
                val gap = MARK_GAP[level]
                val wobble = POSITION_ERROR[level] * sin(ball.rollAngle * 0.05f + player.slotIndex * 1.9f)
                var markX = oppX + gx / gd * gap + wobble
                val markY = oppY + gy / gd * gap - wobble * 0.7f
                // Zagueiro não abandona a linha para perseguir o atacante
                if (player.role == PositionRole.CB) markX = markX.coerceIn(anchorX - 11f, anchorX + 11f)
                player.aiState = AiState.MARK_OPPONENT
                player.aiTargetX = markX
                player.aiTargetY = markY
                return steerToTarget(player, markX, markY, sprint = hypot(markX - player.x, markY - player.y) > 5f - level, deadzone = 0.35f)
            }

            player.aiState = AiState.COVER_SPACE
            player.aiTargetX = anchorX
            player.aiTargetY = anchorY
            val dist = hypot(anchorX - player.x, anchorY - player.y)
            return steerToTarget(player, anchorX, anchorY, sprint = dist > 9f)
        }

        // IN POSSESSION — Role-based attacking movement
        if (ball.ownerId == null && isPresser) {
            player.aiState = AiState.INTERCEPT
            player.aiTargetX = ball.x
            player.aiTargetY = ball.y
            return steerToTarget(player, ball.x, ball.y, sprint = true, deadzone = 0.2f)
        }

        if (player.giveAndGoTimer > 0f) {
            val runX = (player.x + attackDir * 12f).coerceIn(-pitchConfig.halfLength + 4f, pitchConfig.halfLength - 4f)
            val runY = (player.y * 0.85f).coerceIn(-pitchConfig.halfWidth + 3f, pitchConfig.halfWidth - 3f)
            player.aiState = AiState.MAKE_RUN
            player.aiTargetX = runX
            player.aiTargetY = runY
            return steerToTarget(player, runX, runY, sprint = true)
        }

        when {
            player.role in listOf(PositionRole.ST, PositionRole.LW, PositionRole.RW) || instruction == IndividualInstruction.GET_IN_BEHIND -> {
                val oppLineX = computeOpponentSecondLastLineX(players, player.side, pitchConfig)
                val counterMode = tactics.buildUp in listOf(TacticalBuildUp.FAST_COUNTER, TacticalBuildUp.LONG_BALL)
                val carrierIsBehind = owner != null && (oppLineX - owner.x) * attackDir > (if (counterMode) 4f else 6f)
                if ((carrierIsBehind || instruction == IndividualInstruction.GET_IN_BEHIND) && hypot(player.x - ball.x, player.y - ball.y) > 7f) {
                    val runX = if (player.side == TeamSide.HOME) (oppLineX - 0.6f) else (oppLineX + 0.6f)
                    val wingWidth = (pitchConfig.halfWidth * 0.50f * tactics.offensiveWidth).coerceIn(8f, pitchConfig.halfWidth - 4f)
                    val runY = when (player.role) {
                        PositionRole.LW -> if (player.side == TeamSide.HOME) -wingWidth else wingWidth
                        PositionRole.RW -> if (player.side == TeamSide.HOME) wingWidth else -wingWidth
                        else -> (anchorY + sin((ball.x * 0.2f)) * 4f).coerceIn(-10f, 10f)
                    }
                    player.aiState = AiState.MAKE_RUN
                    player.aiTargetX = runX
                    player.aiTargetY = runY
                    return steerToTarget(player, runX, runY, sprint = true)
                }
                val (openX, openY) = findSpace(player, anchorX, anchorY, owner, players, level, pitchConfig)
                player.aiState = AiState.SUPPORT_ATTACK
                player.aiTargetX = openX
                player.aiTargetY = openY
                return steerToTarget(player, openX, openY, sprint = false)
            }
            player.role in listOf(PositionRole.LB, PositionRole.RB) && instruction != IndividualInstruction.STAY_BACK -> {
                val sameFlank = (player.y * ball.y > 0f) && (ball.x * attackDir > -5f)
                val maxFlankX = pitchConfig.halfLength - 10f
                val maxFlankY = pitchConfig.halfWidth - 6f
                val targetX = if (sameFlank) (ball.x + attackDir * 9f).coerceIn(-maxFlankX, maxFlankX) else anchorX
                val targetY = if (sameFlank) (if (anchorY < 0f) -maxFlankY else maxFlankY) else anchorY
                player.aiState = if (sameFlank) AiState.MAKE_RUN else AiState.HOLD_FORMATION
                player.aiTargetX = targetX
                player.aiTargetY = targetY
                return steerToTarget(player, targetX, targetY, sprint = sameFlank)
            }
            player.role in listOf(PositionRole.CAM, PositionRole.CM) || instruction == IndividualInstruction.FREE_ROAM -> {
                val supportSpread = if (tactics.buildUp == TacticalBuildUp.POSSESSION) 6.5f else 9.5f
                val maxMidX = pitchConfig.halfLength - 9f
                val maxMidY = pitchConfig.halfWidth - 4f
                val triX = (anchorX * 0.55f + (ball.x + attackDir * 6f) * 0.45f).coerceIn(-maxMidX, maxMidX)
                val triY = (anchorY * 0.65f + (ball.y + (if (anchorY > ball.y) supportSpread else -supportSpread)) * 0.35f).coerceIn(-maxMidY, maxMidY)
                val (openX, openY) = findSpace(player, triX, triY, owner, players, level, pitchConfig)
                player.aiState = AiState.SUPPORT_ATTACK
                player.aiTargetX = openX
                player.aiTargetY = openY
                return steerToTarget(player, openX, openY, sprint = false)
            }
            else -> {
                // StickOnUserPassline avoidance: step out of direct carrier-to-goal shadow to offer clean triangle
                val adjustedY = if (owner != null && owner.side == player.side && owner.id != player.id) {
                    val oppGoalX = if (player.side == TeamSide.HOME) pitchConfig.halfLength else -pitchConfig.halfLength
                    val shadowDist = pointToSegmentDistance(anchorX, anchorY, owner.x, owner.y, oppGoalX, 0f)
                    if (shadowDist < 2.4f) {
                        (anchorY + (if (anchorY >= owner.y) 3.8f else -3.8f)).coerceIn(-pitchConfig.halfWidth + 3f, pitchConfig.halfWidth - 3f)
                    } else anchorY
                } else anchorY
                player.aiState = AiState.HOLD_FORMATION
                player.aiTargetX = anchorX
                player.aiTargetY = adjustedY
                return steerToTarget(player, anchorX, adjustedY, sprint = false)
            }
        }
    }

    /** Afasta quem não está pressionando de companheiros colados e do próprio dono da bola. */
    private fun spread(p: SimPlayer, d: AiDecision, players: List<SimPlayer>, owner: SimPlayer?): AiDecision {
        var x = d.moveX
        var y = d.moveY
        for (m in players) {
            if (m.id == p.id || m.side != p.side || m.isSentOff) continue
            val radius = if (m.id == owner?.id) 7f else 4f
            val dx = p.x - m.x
            val dy = p.y - m.y
            val dist = hypot(dx, dy)
            if (dist < radius && dist > 0.1f) {
                val push = (radius - dist) / radius * 1.2f
                x += dx / dist * push
                y += dy / dist * push
            }
        }
        val mag = hypot(x, y)
        return if (mag > 1f) d.copy(moveX = x / mag, moveY = y / mag) else d.copy(moveX = x, moveY = y)
    }

    /** Cada marcador pega um adversário diferente, começando pelos mais perigosos. */
    private fun assignMarks(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        pressers: Set<String>,
        controlledPlayerId: String?,
        level: Int,
        pitchConfig: PitchConfig
    ): Map<String, SimPlayer> {
        val ownGoalX = if (side == TeamSide.HOME) -pitchConfig.halfLength else pitchConfig.halfLength
        val free = players.filter {
            it.side == side && !it.isSentOff && it.id != controlledPlayerId && it.id !in pressers &&
                (it.role.line == LineGroup.DEFENSE || it.role == PositionRole.CDM ||
                    (level >= 2 && it.role.line == LineGroup.MIDFIELD))
        }.toMutableList()
        val threats = players.filter {
            it.side != side && !it.isSentOff && it.role != PositionRole.GK && it.id != ball.ownerId &&
                abs(it.x - ownGoalX) < pitchConfig.pitchLength * 0.65f
        }.sortedBy { hypot(it.x - ownGoalX, it.y) }

        val result = HashMap<String, SimPlayer>()
        for (opp in threats) {
            val marker = free.minByOrNull { hypot(it.x - opp.x, it.y - opp.y) } ?: break
            if (hypot(marker.x - opp.x, marker.y - opp.y) > 16f + level * 2f) continue
            result[marker.id] = opp
            free.remove(marker)
        }
        return result
    }

    /** Sem a bola: se estiver marcado ou com a linha de passe fechada, procura um espaço livre perto. */
    private fun findSpace(
        player: SimPlayer,
        x: Float,
        y: Float,
        owner: SimPlayer?,
        players: List<SimPlayer>,
        level: Int,
        pitchConfig: PitchConfig
    ): Pair<Float, Float> {
        if (owner == null || level < 1) return x to y
        val opponents = players.filter { it.side != player.side && !it.isSentOff }
        fun open(px: Float, py: Float) = min(
            opponents.minOfOrNull { hypot(it.x - px, it.y - py) } ?: 10f,
            (opponents.minOfOrNull { pointToSegmentDistance(it.x, it.y, owner.x, owner.y, px, py) } ?: 10f) * 2f
        )
        if (open(x, y) > 4f) return x to y
        val maxX = pitchConfig.halfLength - 3f
        val maxY = pitchConfig.halfWidth - 3f
        val wide = if (level >= 3) listOf(0f to 8f, 0f to -8f, 7f to 0f) else emptyList()
        return (listOf(0f to 5f, 0f to -5f, 4f to 3f, 4f to -3f, -4f to 0f) + wide)
            .map { (dx, dy) -> (x + dx).coerceIn(-maxX, maxX) to (y + dy).coerceIn(-maxY, maxY) }
            .maxByOrNull { open(it.first, it.second) } ?: (x to y)
    }

    private fun findBestPassOption(
        carrier: SimPlayer,
        teammates: List<SimPlayer>,
        opponents: List<SimPlayer>,
        attackDir: Float,
        buildUp: TacticalBuildUp = TacticalBuildUp.BALANCED,
        level: Int = TEAMMATE_LEVEL
    ): SimPlayer? {
        var best: SimPlayer? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (t in teammates) {
            val dist = hypot(t.x - carrier.x, t.y - carrier.y)
            if (dist < 4.5f || dist > (if (buildUp == TacticalBuildUp.LONG_BALL) 46f else 38f)) continue

            val laneClearance = opponents.minOfOrNull { opp ->
                pointToSegmentDistance(opp.x, opp.y, carrier.x, carrier.y, t.x, t.y)
            } ?: 10f
            if (laneClearance < 0.6f + level * 0.3f && buildUp != TacticalBuildUp.LONG_BALL) continue

            val forwardGain = (t.x - carrier.x) * attackDir
            val spaceAroundTarget = opponents.minOfOrNull { hypot(it.x - t.x, it.y - t.y) } ?: 12f
            val runBonus = if (t.aiState == AiState.MAKE_RUN) 6.5f else 0f
            val forwardWeight = when (buildUp) {
                TacticalBuildUp.POSSESSION -> 0.25f
                TacticalBuildUp.FAST_COUNTER -> 0.95f
                TacticalBuildUp.LONG_BALL -> 1.15f
                TacticalBuildUp.BALANCED -> 0.55f
            }

            val score = forwardGain * forwardWeight +
                spaceAroundTarget.coerceAtMost(10f) * 1.1f +
                laneClearance.coerceAtMost(6f) * 1.4f +
                runBonus -
                (dist * (if (buildUp == TacticalBuildUp.POSSESSION) 0.25f else 0.14f))

            if (score > bestScore) {
                bestScore = score
                best = t
            }
        }
        return best
    }

    private fun computeOpponentSecondLastLineX(players: List<SimPlayer>, attackingSide: TeamSide, pitchConfig: PitchConfig): Float {
        val defenderXs = players.filter { it.side != attackingSide && !it.isSentOff }
            .map { it.x }
        return if (attackingSide == TeamSide.HOME) {
            defenderXs.sortedDescending().getOrElse(1) { pitchConfig.halfLength - 5f }
        } else {
            defenderXs.sorted().getOrElse(1) { -pitchConfig.halfLength + 5f }
        }
    }

    private fun steerToTarget(
        player: SimPlayer,
        targetX: Float,
        targetY: Float,
        sprint: Boolean,
        deadzone: Float = 0.65f
    ): AiDecision {
        val dx = targetX - player.x
        val dy = targetY - player.y
        val dist = hypot(dx, dy)
        if (dist <= deadzone) {
            return AiDecision(0f, 0f, false)
        }
        val scale = (dist / 2.2f).coerceIn(0.35f, 1.0f)
        return AiDecision((dx / dist) * scale, (dy / dist) * scale, sprint)
    }

    private fun pointToSegmentDistance(
        px: Float, py: Float,
        ax: Float, ay: Float,
        bx: Float, by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return hypot(px - cx, py - cy)
    }
}
