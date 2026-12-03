package com.orbiter.core.model

/**
 * The transition families this editor can represent.
 *
 * Only [CROSSFADE] survives because it is the only family the rest of the model still
 * names. The renderer in Media3 1.5.1 cannot draw it, so the effects sheet does not offer
 * it as a choice; a transition's real, visible property this round is its duration on the
 * timeline. Keeping the enum value means old projects still round-trip their stored name.
 */
enum class TransitionType {
    CROSSFADE,
}
