package br.nwar.api;

import br.nwar.core.Msg;
import net.minecraftforge.eventbus.api.Event;

/**
 * Disparado no MinecraftForge.EVENT_BUS (lado servidor) a cada acontecimento político.
 * A chave segue o formato nwar.news.* (ex.: nwar.news.war_declared).
 */
public class NationNewsEvent extends Event {
    private final Msg news;
    public NationNewsEvent(Msg news) { this.news = news; }
    public Msg news() { return news; }
}
