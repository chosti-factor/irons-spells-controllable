package net.minecraftforge.eventbus.api;
public interface IEventBus { <T extends Event> void addListener(EventPriority p, boolean receiveCancelled, Class<T> type, java.util.function.Consumer<T> c); }
