package org.liupack.varianthub.build

import org.liupack.varianthub.discovery.Issue

/**
 * 计划生成结果。
 *
 * @author LiuPack
 */
sealed interface BuildPlanOutcome {
    data class Ready(val plan: BuildPlan) : BuildPlanOutcome

    data class Rejected(val issues: List<Issue>) : BuildPlanOutcome
}
