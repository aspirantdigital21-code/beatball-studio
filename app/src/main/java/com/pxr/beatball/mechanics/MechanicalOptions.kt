package com.pxr.beatball.mechanics

/** Independent opt-in settings. No legacy path or physics settings are overwritten. */
enum class Mechanism(val label:String,val guide:Boolean=false) {
    HINGE("Hinged paddle"), ROTOR("Rotating platform"), SPRING("Spring launcher"),
    SHUTTLE("Horizontal shuttle"), ELEVATOR("Vertical elevator"), PENDULUM("Swinging paddle"),
    FLIPPER("Pinball flipper"), SEESAW("Seesaw"), GATE("Timed gate"),
    CURVED_RAIL("Curved rolling rail",true), CONVEYOR("Conveyor track",true),
    SPIRAL("Spiral track",true), LOOP("Loop track",true)
}
data class MechanicalOptions(
    val enabled:Boolean=false,
    val mechanisms:Set<Mechanism> = Mechanism.entries.toSet(),
    val intensity:Int=65,
    val density:Int=70
) {
    val active get()=enabled && mechanisms.isNotEmpty() && density>0
    fun normalized()=copy(intensity=intensity.coerceIn(0,100),density=density.coerceIn(0,100))
}
