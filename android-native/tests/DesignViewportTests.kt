package org.tycoon2.nativegame
fun designViewportTests(){
    check(DesignViewport(1440,810).bounds(363,112,950,551)==DesignBounds(363,112,1313,663));println("PASS design: reference coordinates")
    val tab=DesignViewport(2048,1536);check(tab.scale>0 && tab.top>0 && tab.left==0f);val rect=tab.bounds(0,0,1440,810);check(rect.left==0&&rect.right==2048&&rect.top==192&&rect.bottom==1344);println("PASS design: 4:3 tablet uniform fit")
    val wide=DesignViewport(2400,1080);check(wide.top==0f&&wide.left>0);val full=wide.bounds(0,0,1440,810);check(full.top==0&&full.bottom==1080&&full.left==240&&full.right==2160);println("PASS design: wide screen uniform fit")
    val small=DesignViewport(720,405);val nav=small.bounds(96,704,1244,80);check(nav.left==48&&nav.right==670&&nav.bottom==392);println("PASS design: navigation fits small display")
    check(runCatching{tab.bounds(1430,0,20,20)}.isFailure);println("PASS design: invalid bounds rejected")
    println("5/5 Design viewport PASS")
}
