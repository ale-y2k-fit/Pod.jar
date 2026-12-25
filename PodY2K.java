import java.io.*;
import java.util.*;
import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.*;
import javax.microedition.io.Connector;
import javax.microedition.io.file.*;
import javax.microedition.media.*;
import javax.microedition.media.control.VolumeControl;

public class PodY2K extends MIDlet {
    private Screen screen;

    protected void startApp() {
        if (screen == null) {
            screen = new Screen(this);
            Display.getDisplay(this).setCurrent(screen);
            screen.open(null);
        }
    }
    protected void pauseApp() {}
    protected void destroyApp(boolean u) { if (screen != null) screen.stop(); }
}

class Screen extends Canvas implements CommandListener, PlayerListener {
    private final PodY2K app;
    private final Command exit = new Command("Esci", Command.EXIT, 1);
    private final Command back = new Command("Indietro", Command.BACK, 1);
    private Vector items = new Vector();
    private String dir, playDir, title = "nessun brano", msg = "";
    private Vector songs = new Vector();
    private int sel, song = -1, volume = 60;
    private Player player;
    private InputStream in;
    private FileConnection file;

    Screen(PodY2K a) {
        app = a;
        addCommand(exit);
        addCommand(back);
        setCommandListener(this);
    }

    // Legge una cartella (null = elenco delle memorie)
    void open(final String path) {
        msg = "carico...";
        repaint();
        new Thread() {
            public void run() {
                try {
                    Vector v = new Vector();
                    Enumeration e;
                    FileConnection fc = null;
                    if (path == null) e = FileSystemRegistry.listRoots();
                    else {
                        fc = (FileConnection) Connector.open("file:///" + path, Connector.READ);
                        e = fc.list();
                    }
                    while (e.hasMoreElements()) {
                        String n = (String) e.nextElement();
                        String l = n.toLowerCase();
                        if (path == null || n.endsWith("/") || l.endsWith(".mp3")
                                || l.endsWith(".wav") || l.endsWith(".mid") || l.endsWith(".amr"))
                            v.addElement(n);
                    }
                    if (fc != null) fc.close();
                    items = v;
                    dir = path;
                    sel = 0;
                    msg = v.size() == 0 ? "cartella vuota" : "";
                } catch (Throwable t) {
                    msg = "errore: " + t.getClass().getName();
                }
                repaint();
            }
        }.start();
    }

    synchronized void stop() {
        try { if (player != null) player.close(); } catch (Throwable t) {}
        try { if (in != null) in.close(); } catch (Throwable t) {}
        try { if (file != null) file.close(); } catch (Throwable t) {}
        player = null;
        in = null;
        file = null;
    }

    private synchronized void play(int i) {
        stop();
        song = i;
        String name = (String) songs.elementAt(i);
        try {
            file = (FileConnection) Connector.open("file:///" + playDir + name, Connector.READ);
            in = file.openInputStream();
            String l = name.toLowerCase();
            String type = l.endsWith(".mp3") ? "audio/mpeg" : l.endsWith(".wav") ? "audio/x-wav"
                    : l.endsWith(".amr") ? "audio/amr" : "audio/midi";
            player = Manager.createPlayer(in, type);
            player.addPlayerListener(this);
            player.realize();
            player.prefetch();
            setVolume();
            player.start();
            title = name;
            msg = "";
        } catch (Throwable t) {
            stop();
            msg = "non riesco a leggerlo";
        }
        repaint();
    }

    private void start(final int i) {
        new Thread() { public void run() { play(i); } }.start();
    }

    private void skip(int step) {
        int n = songs.size();
        if (n > 0) start((song + step + n) % n);
    }

    private void setVolume() {
        if (player == null) return;
        VolumeControl v = (VolumeControl) player.getControl("VolumeControl");
        if (v != null) v.setLevel(volume);
    }

    public void playerUpdate(Player p, String event, Object data) {
        if (p == player && END_OF_MEDIA.equals(event)) skip(1);
    }

    private void choose() {
        if (items.size() == 0) return;
        String n = (String) items.elementAt(sel);
        if (dir == null || n.endsWith("/")) {
            open(dir == null ? n : dir + n);
        } else {
            songs = new Vector();
            for (int i = 0; i < items.size(); i++) {
                String s = (String) items.elementAt(i);
                if (!s.endsWith("/")) songs.addElement(s);
            }
            playDir = dir;
            start(songs.indexOf(n));
        }
    }

    public void commandAction(Command c, Displayable d) {
        if (c == exit) {
            stop();
            app.notifyDestroyed();
        } else if (dir != null) {
            int cut = dir.lastIndexOf('/', dir.length() - 2);
            open(cut < 0 ? null : dir.substring(0, cut + 1));
        }
    }

    protected void keyPressed(int key) {
        int a = getGameAction(key);
        if (key == '*' || key == '#') {
            volume = Math.max(0, Math.min(100, volume + (key == '#' ? 10 : -10)));
            setVolume();
        } else if (a == UP && items.size() > 0) sel = (sel + items.size() - 1) % items.size();
        else if (a == DOWN && items.size() > 0) sel = (sel + 1) % items.size();
        else if (a == LEFT) skip(-1);
        else if (a == RIGHT) skip(1);
        else if (a == FIRE) choose();
        else if (key == ' ' || key == '0') toggle();
        repaint();
    }

    private synchronized void toggle() {
        try {
            if (player == null) return;
            if (player.getState() == Player.STARTED) player.stop();
            else player.start();
        } catch (MediaException e) {
            msg = "errore audio";
        }
    }

    protected void paint(Graphics g) {
        int w = getWidth(), h = getHeight();
        Font f = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setFont(f);
        int row = f.getHeight() + 2;

        // sfondo cromato a righe
        for (int y = 0; y < h; y += 2) {
            g.setColor(0xD8E6F3); g.drawLine(0, y, w, y);
            g.setColor(0xC3D5E8); g.drawLine(0, y + 1, w, y + 1);
        }
        // barra del titolo
        g.setColor(0x2F6FD0); g.fillRect(0, 0, w, row + 4);
        g.setColor(0x8FC0FF); g.fillRect(0, 0, w, 3);
        g.setColor(0xFFFFFF);
        g.drawString("* PodY2K *", w / 2, 4, Graphics.TOP | Graphics.HCENTER);

        int top = row + 8, bottom = h - row * 2 - 10;
        int visible = Math.max(1, (bottom - top) / row);
        int first = Math.max(0, sel - visible + 1);
        g.setColor(0xFFFFFF); g.fillRoundRect(4, top - 2, w - 8, bottom - top + 4, 10, 10);
        g.setClip(6, top, w - 12, bottom - top);
        for (int i = first; i < items.size() && i < first + visible; i++) {
            int y = top + (i - first) * row;
            if (i == sel) { g.setColor(0xFF4FA3); g.fillRect(6, y, w - 12, row); }
            g.setColor(i == sel ? 0xFFFFFF : 0x202040);
            g.drawString((String) items.elementAt(i), 10, y + 1, Graphics.TOP | Graphics.LEFT);
        }
        g.setClip(0, 0, w, h);

        // riquadro "in riproduzione"
        g.setColor(0x202040); g.fillRoundRect(4, bottom + 5, w - 8, row * 2 + 2, 10, 10);
        g.setClip(8, bottom + 5, w - 16, row * 2 + 2);
        g.setColor(0x7CFFCB);
        g.drawString(msg.length() > 0 ? msg : title, 10, bottom + 6, Graphics.TOP | Graphics.LEFT);
        g.drawString("vol " + volume + "%  (* -  # +)", 10, bottom + 6 + row, Graphics.TOP | Graphics.LEFT);
        g.setClip(0, 0, w, h);
    }
}
