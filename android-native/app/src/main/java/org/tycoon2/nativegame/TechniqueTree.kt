package org.tycoon2.nativegame

/** A projection of the real technology catalogue; the tree grants no independent unlocks. */
enum class TechniqueState { MASTERED, IN_PROGRESS, NEED_ERA, NEED_BASE, NEED_TECHNIQUE, AVAILABLE }
data class TechniqueNode(val technique:EngineTechnique,val state:TechniqueState,val remaining:Int?,val prerequisite:EngineTechnique?,val earliestMonth:Int)
data class TechniqueBranch(val root:TechniqueNode,val children:List<TechniqueNode>)
object TechniqueTree {
    fun nodes(g:Game,role:String):List<TechniqueNode>{
        require(g.extendedCatalog&&role in listOf("Двигатель","Трансмиссия"))
        return EngineTechnique.entries.filter{it.role==role}.map{t->
            val due=g.techniqueDue(t)
            val state=when{
                g.techniqueReady(t)->TechniqueState.MASTERED
                due!=null->TechniqueState.IN_PROGRESS
                g.month<t.earliest->TechniqueState.NEED_ERA
                !g.canDevelop(role,0)->TechniqueState.NEED_BASE
                t.prerequisite?.let{!g.techniqueReady(it)}==true->TechniqueState.NEED_TECHNIQUE
                else->TechniqueState.AVAILABLE
            }
            TechniqueNode(t,state,due?.let{(it-g.month).coerceAtLeast(0)},t.prerequisite,t.earliest)
        }
    }
    fun branches(g:Game,role:String):List<TechniqueBranch>{
        val nodes=nodes(g,role)
        // The current catalogue has at most one dependent level. Fail visibly if it changes.
        require(nodes.all{n->n.prerequisite==null||nodes.any{it.technique==n.prerequisite&&it.prerequisite==null}})
        return nodes.filter{it.prerequisite==null}.map{root->TechniqueBranch(root,nodes.filter{it.prerequisite==root.technique})}
    }
}
