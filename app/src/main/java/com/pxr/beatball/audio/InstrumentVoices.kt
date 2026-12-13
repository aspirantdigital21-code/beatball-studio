package com.pxr.beatball.audio

import kotlin.math.*

/** Lightweight original physical-inspired voices, not sampled acoustic recordings.
 * Each supported voice has a distinct transient, spectrum and decay. */
internal object InstrumentVoices {
    fun sample(instrument:String,phase:Double,t:Double,noise:Double):Double {
        fun h(r:Double)=sin(phase*r)
        fun decay(k:Double)=exp(-k*t)
        return when(instrument){
            "kalimba" -> (.82*h(1.0)+.23*h(2.76)*decay(12.0)+.09*h(5.4)*decay(28.0))*decay(3.5)
            "glass" -> (.60*h(1.0)+.31*h(2.01)*decay(4.0)+.17*h(3.95)*decay(9.0)+.08*h(6.7)*decay(15.0))*decay(2.4)
            "santoor" -> (.62*h(1.0)+.26*sin(phase*1.003)+.24*h(2.0)*decay(7.0)+.16*h(3.0)*decay(12.0))*decay(4.6)
            "sitar" -> (.55*h(1.0)+.22*h(2.0)+.18*h(3.0)+.10*h(4.01)+.08*h(6.0))*decay(2.8)*(1+.07*sin(2*PI*5*t))
            "tumbi" -> (.64*h(1.0)+.26*h(2.0)+.19*h(4.0))*decay(9.0)
            "tuntune" -> (.70*h(1.0)+.26*h(2.0)+.12*h(3.0))*decay(5.5)
            "bansuri" -> .81*sin(phase+.11*sin(2*PI*5*t))+.12*h(2.0)+.035*h(3.0)+.025*noise
            "algoza" -> .60*h(1.0)+.23*sin(phase*1.008)+.13*h(3.0)+.035*noise
            "nadaswaram" -> .48*h(1.0)+.24*h(2.0)+.19*h(3.0)+.09*h(5.0)+.05*h(7.0)
            "harmonium","reed" -> .55*h(1.0)+.23*h(2.0)+.16*h(3.0)+.065*h(5.0)
            "tanpura" -> (.53*h(1.0)+.28*h(2.0)+.20*h(3.0)+.08*h(5.0))*decay(.45)
            "piano" -> (.62*h(1.0)+.30*h(2.002)*decay(2.0)+.18*h(3.012)*decay(5.0)+.07*h(5.03)*decay(8.0))*decay(2.0)
            "keys" -> (.72*sin(phase+.65*sin(phase*2)*decay(2.0))+.10*h(2.0))*decay(1.7)
            "strings" -> .45*h(1.0)+.17*sin(phase*1.004)+.14*h(2.0)+.10*h(3.0)+.05*h(4.0)
            "brass" -> .55*h(1.0)+.24*h(2.0)+.15*h(3.0)+.09*h(5.0)
            "guitar" -> (.61*h(1.0)+.24*h(2.0)+.17*h(3.0)+.09*h(4.0))*decay(3.0)
            "oud" -> (.65*h(1.0)+.20*h(2.0)+.15*h(3.0)+.07*h(5.0))*decay(4.2)
            "marimba" -> (.90*h(1.0)+.17*h(4.0)*decay(18.0)+.08*h(10.0)*decay(35.0))*decay(5.4)
            "bell" -> (.60*h(1.0)+.27*h(2.4)*decay(3.0)+.16*h(4.1)*decay(7.0))*decay(1.8)
            "synth" -> .60*h(1.0)+.22*h(2.0)+.14*h(3.0)+.06*h(5.0)
            "chip" -> .68*h(1.0)+.23*h(3.0)+.13*h(5.0)+.08*h(7.0)
            "pad" -> .58*h(1.0)+.21*sin(phase*1.003)+.13*h(2.0)
            "bass" -> .80*h(1.0)+.21*h(2.0)+.08*h(3.0)
            "subbass" -> .94*h(1.0)+.06*h(2.0)
            "kick" -> sin(2*PI*(48*t+2.4*(1-exp(-40*t))))*decay(15.0)
            "dhol_low","dhol" -> (.72*sin(2*PI*(65*t+1.8*(1-exp(-24*t))))+.20*sin(2*PI*142*t)+.12*noise)*decay(12.0)
            "dholak" -> (.58*sin(2*PI*125*t)+.22*sin(2*PI*212*t)+.24*noise)*decay(17.0)
            "dholki" -> (.54*sin(2*PI*165*t)+.26*sin(2*PI*286*t)+.25*noise)*decay(21.0)
            "tabla" -> (.58*h(1.0)+.27*h(2.0)+.15*h(3.01)+.07*noise)*decay(15.0)
            "chenda" -> (.42*sin(2*PI*185*t)+.22*sin(2*PI*311*t)+.35*noise)*decay(13.0)
            "thavil" -> (.60*sin(2*PI*135*t)+.24*sin(2*PI*257*t)+.24*noise)*decay(11.0)
            "darbuka" -> (.64*sin(2*PI*110*t)+.23*sin(2*PI*320*t)+.17*noise)*decay(22.0)
            "conga" -> (.65*sin(2*PI*195*t)+.19*sin(2*PI*313*t)+.12*noise)*decay(18.0)
            "timpani" -> (.73*sin(2*PI*82*t)+.24*sin(2*PI*123*t)+.12*noise)*decay(7.0)
            "manjira","chimta" -> (.43*sin(2*PI*1700*t)+.25*sin(2*PI*2371*t)+.20*sin(2*PI*3410*t)+.15*noise)*decay(if(instrument=="manjira")15.0 else 24.0)
            "cowbell" -> (.60*sin(2*PI*540*t)+.35*sin(2*PI*845*t))*decay(12.0)
            "snare" -> (.72*noise+.27*sin(2*PI*180*t))*decay(22.0)
            "rim","wood" -> (.54*sin(2*PI*820*t)+.32*noise)*decay(48.0)
            "hat","shaker" -> (.75*noise+.22*sin(2*PI*6310*t))*decay(if(instrument=="hat")65.0 else 34.0)
            else -> h(1.0)*decay(3.0)
        }
    }
    fun attack(instrument:String,role:PocketRole):Double=when(instrument){
        "strings","pad","tanpura"->.06
        "bansuri","algoza","nadaswaram","brass","harmonium","reed"->.025
        else->if(role==PocketRole.PERCUSSION).0015 else .004
    }
}
