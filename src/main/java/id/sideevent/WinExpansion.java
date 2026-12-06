package id.sideevent;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

final class WinExpansion extends PlaceholderExpansion {
  private final SideEvent plugin;

  WinExpansion(SideEvent p) {
    plugin = p;
  }

  @Override
  public String getIdentifier() {
    return "event";
  }

  @Override
  public String getAuthor() {
    return "SideEvent";
  }

  @Override
  public String getVersion() {
    return plugin.getPluginMeta().getVersion();
  }

  @Override
  public boolean persist() {
    return true;
  }

  @Override
  public String onRequest(OfflinePlayer p, String params) {
    return p != null && params.equalsIgnoreCase("win")
        ? String.valueOf(plugin.wins.get(p.getUniqueId()))
        : null;
  }
}
