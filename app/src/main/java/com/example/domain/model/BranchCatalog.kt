package com.example.domain.model

import com.example.data.local.BranchEntity

object BranchCatalog {
    const val BRANCH_ROBINSON_CODE = "2249"
    const val BRANCH_SM_PUERTO_CODE = "2381"

    val branchRobinson = BranchEntity(
        code = BRANCH_ROBINSON_CODE,
        name = "NBS ROBINSON PALAWAN",
        shortName = "Robinson Palawan",
        accentKey = "LIME"
    )

    val branchSmPuerto = BranchEntity(
        code = BRANCH_SM_PUERTO_CODE,
        name = "NBS SM CITY PUERTO PRINCESA",
        shortName = "SM Puerto Princesa",
        accentKey = "YELLOW"
    )

    val initialBranches: List<BranchEntity> = listOf(branchRobinson, branchSmPuerto)

    fun defaultByCode(code: String): BranchEntity {
        return initialBranches.firstOrNull { it.code == code }
            ?: BranchEntity(code = code, name = code, shortName = code, accentKey = "PINK")
    }
}
