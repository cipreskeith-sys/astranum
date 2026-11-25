package astranum.story;

public enum StoryPlanet {
    MERCURY("Mercury", "Identity",
            "A name flickers through the static, just out of reach. I am an astronaut. "
          + "The mission patch on my sleeve is real, and so is the feeling that I am not alone."),
    VENUS("Venus", "The Original Mission",
            "We were sent to chart Venus's atmosphere and the signal relays that would guide future crews. "
          + "I remember the countdown, and how proud we all were."),
    EARTH("Earth", "Memories of Home",
            "A kitchen window in the early morning. Someone is laughing, and a voice I know says, "
          + "'Come back safe.'"),
    MARS("Mars", "The Spaceship Accident",
            "A warning alarm. A hull breach. The ship spinning out of control. "
          + "The last clear thing I remember is the lights turning red."),
    JUPITER("Jupiter", "A Mysterious Signal",
            "Before the crash, a signal came from beyond the Jovian moons. It repeated the same pattern, "
          + "as if someone was waiting for an answer."),
    SATURN("Saturn", "The Missing Crew",
            "My crew was with me in the ring shadow. Their voices fade into static, and I cannot tell "
          + "whether they escaped or were left behind."),
    URANUS("Uranus", "The Truth Behind the Incident",
            "The incident was not an accident. Someone changed our course before we left orbit, "
          + "and I signed off on it without asking why."),
    NEPTUNE("Neptune", "The Final Memory",
            "The signal was a message from my past self, sent to guide me here. My crew is out there, "
          + "and we are going home together.");

    private final String displayName;
    private final String theme;
    private final String memory;

    StoryPlanet(String displayName, String theme, String memory) {
        this.displayName = displayName;
        this.theme = theme;
        this.memory = memory;
    }

    public String displayName() { return displayName; }
    public String theme()       { return theme; }
    public String memory()      { return memory; }
}
