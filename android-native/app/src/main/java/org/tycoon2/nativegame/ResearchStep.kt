package org.tycoon2.nativegame

/** Owned designs are usable under licence; mastery and engineering are separate. */
data class ResearchStep(val role:String,val model:Int,val licensed:Boolean,val due:Int?,val mastered:Boolean,val canStudy:Boolean)
