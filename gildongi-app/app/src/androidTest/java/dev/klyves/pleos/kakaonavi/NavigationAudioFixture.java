package dev.klyves.pleos.kakaonavi;

/** Test-only construction of the same observed audio states used by KakaoNavigator. */
public final class NavigationAudioFixture {
    private NavigationAudioFixture() {}

    public static NavigationState state(NavigationState.Phase phase, Boolean audioPlaying) {
        return new NavigationState(phase, NavigationState.Error.NONE, null,
                -1, -1, "", "", "", true, true,
                0, 0, false, null, null, null, 0, false, audioPlaying);
    }
}
