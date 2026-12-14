package dev.lumen.util;

/** Implemented on GuiNewChat by a mixin. */
public interface ChatAccess {
    /** Full text of the chat message under the given raw mouse position, or null. */
    String lumen$messageAt(int mouseX, int mouseY);
    /** The player name under the given raw mouse position; when the word there is not one, the name of whoever sent that line. Null for neither. */
    String lumen$nameAt(int mouseX, int mouseY);
}
