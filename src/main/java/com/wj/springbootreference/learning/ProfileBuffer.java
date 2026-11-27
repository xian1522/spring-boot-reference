package com.wj.springbootreference.learning;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ProfileBuffer {

    static class Event {
        final String type, name, value;
        Event(String type, String name, String value) { this.type = type; this.name = name; this.value = value; }
    }

    static class Interpreter {
        final List<Event> queue = new ArrayList<>();
        int cursor;
        final List<String> path = new ArrayList<>();
        final List<String> applied = new ArrayList<>();
        final ProfileBuffer profile;

        Interpreter(Set<String> activeProfiles) { this.profile = new ProfileBuffer(this, activeProfiles); }

        void play(List<Event> events) { queue.addAll(events); run(); }

        void run() {
            while (cursor < queue.size()) {
                Event e = queue.get(cursor);
                if ("START".equals(e.type)) {
                    startElement(e);          // EventPlayer: 先执行
                    fireInPlay(e);            // 再抄送监听器
                } else {
                    fireInPlay(e);            // EventPlayer: END 先抄送
                    endElement(e);            // 再执行
                }
                cursor++;
            }
        }

        void fireInPlay(Event e) { if (profile.intercepting()) profile.inPlay(e); }

        void startElement(Event e) {
            path.add(e.name);
            action(e, true);
        }

        void endElement(Event e) {
            action(e, false);
            path.remove(path.size() - 1);
        }

        void action(Event e, boolean isStart) {
            String kind = lookup(e);
            switch (kind) {
                case "PROFILE": if (isStart) profile.begin(e.value); else profile.end(); break;
                case "NOP": break;                                  // pass1 抑制: springProfile 子元素不执行
                case "LOGGER":
                    if (isStart) applied.add("LOGGER " + e.name + " level=" + e.value);
                    else applied.add("LOGGER " + e.name + " </end>");
                    break;
                default: if (isStart) applied.add("CONFIG <" + e.name + ">");
            }
        }

        String lookup(Event e) {
            if ("springProfile".equals(e.name)) return "PROFILE";
            int n = path.size();
            if (n >= 2 && "springProfile".equals(path.get(n - 2))) return "NOP";
            if ("logger".equals(e.name)) return "LOGGER";
            return "CONFIG";
        }

        void replay(List<Event> inner) { queue.addAll(cursor + 1, inner); }
    }

    private final Interpreter interpreter;
    private final Set<String> active;
    private List<Event> events;
    private int depth;
    private boolean accept;

    ProfileBuffer(Interpreter interpreter, Set<String> active) { this.interpreter = interpreter; this.active = active; }

    boolean intercepting() { return events != null; }

    void begin(String profile) {
        depth++;
        if (depth != 1) return;
        accept = accepts(profile);
        events = new ArrayList<>();
    }

    boolean accepts(String profile) {
        return profile.startsWith("!") ? !active.contains(profile.substring(1)) : active.contains(profile);
    }

    void inPlay(Event e) { events.add(e); }

    void end() {
        depth--;
        if (depth != 0) return;
        List<Event> inner = events;
        events = null;
        inner.remove(0);
        inner.remove(inner.size() - 1);
        if (accept) interpreter.replay(inner);
    }

    public static void main(String[] args) {
        List<Event> events = List.of(
                new Event("START", "configuration", null),
                new Event("START", "springProfile", "dev"),
                new Event("START", "logger", "probe.dev"),
                new Event("END", "logger", null),
                new Event("END", "springProfile", null),
                new Event("START", "springProfile", "!dev"),
                new Event("START", "logger", "probe.prod"),
                new Event("END", "logger", null),
                new Event("END", "springProfile", null),
                new Event("END", "configuration", null));
        run("active=dev  (dev块重放执行, !dev块丢弃)", events, Set.of("dev"));
//        run("active=prod (!dev块重放执行, dev块丢弃)", events, Set.of("prod"));
    }

    static void run(String title, List<Event> events, Set<String> active) {
        Interpreter interpreter = new Interpreter(active);
        interpreter.play(events);
        System.out.println("== " + title + " ==");
        interpreter.applied.forEach(line -> System.out.println("  " + line));
        System.out.println();
    }
}
