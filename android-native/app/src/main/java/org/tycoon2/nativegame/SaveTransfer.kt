package org.tycoon2.nativegame

/** Portable, explicitly versioned save envelope, validated before replacement. */
object SaveTransfer {
    const val MAX_BYTES=16*1024*1024
    data class Restored(val game:Game,val elapsed:Long,val keepScreen:Boolean)
    fun encode(edition:Edition,world:String,elapsed:Long,keepScreen:Boolean):String {
        Game.decode(edition,world);require(elapsed in 0 until GameClock().monthMillis)
        val p=java.util.Properties();p.setProperty("format","tycoon-save-1");p.setProperty("edition",edition.name);p.setProperty("world",world);p.setProperty("elapsed",elapsed.toString());p.setProperty("keepScreen",keepScreen.toString())
        return java.io.StringWriter().also{p.store(it,null)}.toString().also{require(it.toByteArray(Charsets.UTF_8).size<=MAX_BYTES)}
    }
    fun decode(edition:Edition,text:String):Restored {
        require(text.toByteArray(Charsets.UTF_8).size<=MAX_BYTES);val p=java.util.Properties().apply{load(java.io.StringReader(text))};require(p.getProperty("format")=="tycoon-save-1" && p.getProperty("edition")==edition.name)
        val elapsed=p.getProperty("elapsed").toLong();require(elapsed in 0 until GameClock().monthMillis)
        return Restored(Game.decode(edition,p.getProperty("world")),elapsed,p.getProperty("keepScreen").toBooleanStrict())
    }
}
