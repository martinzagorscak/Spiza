package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl

/** The real limits, except the recipe lengths, which tests can make small and distinct (to tell which limit is applied where). */
internal class FakeConstraintsManager(
    override val maxRecipeNameLength: Int = ConstraintsManagerImpl.maxRecipeNameLength,
    override val maxRecipeLinkLength: Int = ConstraintsManagerImpl.maxRecipeLinkLength,
    override val maxRecipeNoteLength: Int = ConstraintsManagerImpl.maxRecipeNoteLength,
) : ConstraintsManager by ConstraintsManagerImpl
