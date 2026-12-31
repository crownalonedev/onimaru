package com.nexomc.nexo.api.events;

/** Stands in for the real event in tests. */
public class NexoItemsLoadedEvent extends org.bukkit.event.Event {
    private static final org.bukkit.event.HandlerList HANDLERS = new org.bukkit.event.HandlerList();
    @Override public org.bukkit.event.HandlerList getHandlers() { return HANDLERS; }
    public static org.bukkit.event.HandlerList getHandlerList() { return HANDLERS; }
}
