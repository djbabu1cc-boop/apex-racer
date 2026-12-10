package com.freebuff.apexracer;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

public class MainActivity extends Activity implements HudView.Listener, SensorEventListener {

    private static final int BG = 0xFF070C12;
    private static final int PANEL = 0xE60A121B;
    private static final int CARD = 0xFF111C27;
    private static final int ACCENT = 0xFFFF6B1A;
    private static final int CYAN = 0xFF23D6F2;
    private static final int TEXT = 0xFFF2F7FB;
    private static final int DIM = 0xFF8FA3B4;

    private FrameLayout root;
    private FrameLayout uiLayer;
    private GLSurfaceView glView;
    private Renderer renderer;
    private HudView hud;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean racing;
    private boolean resultShown;

    private int raceTrack, raceLaps, raceRivals, raceMode, raceLevel, raceCar;

    private SensorManager sensors;
    private Sensor accelerometer;
    private boolean sensorRegistered;

    private final Runnable pump = new Runnable() {
        @Override
        public void run() {
            if (!racing) return;
            if (renderer.snap.state == 2 && !resultShown) {
                resultShown = true;
                showResults();
                return;
            }
            handler.postDelayed(this, 180);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        Prefs.init(this);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensors != null) accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(3);
        glView.setEGLConfigChooser(makeChooser());
        glView.setPreserveEGLContextOnPause(true);
        renderer = new Renderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(glView, match());

        hud = new HudView(this, renderer.snap, renderer.input);
        hud.setVisibility(View.GONE);
        hud.setListener(this);
        root.addView(hud, match());

        uiLayer = new FrameLayout(this);
        root.addView(uiLayer, match());

        setContentView(root);
        setImmersive();
        showMenu();
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void setImmersive() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) setImmersive();
    }

    // ------------------------------------------------------------- lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        glView.onResume();
        if (racing && Prefs.controls == 1 && sensors != null && accelerometer != null && !sensorRegistered) {
            sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            sensorRegistered = true;
        }
        if (racing) handler.postDelayed(pump, 200);
    }

    @Override
    protected void onPause() {
        super.onPause();
        glView.onPause();
        handler.removeCallbacks(pump);
        if (sensorRegistered) {
            sensors.unregisterListener(this);
            sensorRegistered = false;
        }
    }

    @Override
    public void onBackPressed() {
        if (racing) {
            if (!resultShown) onPausePressed();
            else quitToMenu();
        } else if (uiLayer.getChildCount() > 0 && uiLayer.getChildAt(0).getTag() != null
                && "menu".equals(uiLayer.getChildAt(0).getTag())) {
            finish();
        } else {
            showMenu();
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!racing || !prefsTilt()) return;
        float v = event.values[0] / 4.6f;
        renderer.input.tilt = MathX.clamp(-v, -1f, 1f);
    }

    private boolean prefsTilt() { return Prefs.controls == 1; }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    // ------------------------------------------------------------- UI helpers

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        return t;
    }

    private TextView sectionLabel(String s) {
        TextView t = label(s, 11, DIM, true);
        t.setLetterSpacing(0.16f);
        return t;
    }

    private GradientDrawable round(int fill, int strokeColor, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (strokeColor != 0) g.setStroke((int) Math.max(1, dp(1)), strokeColor);
        return g;
    }

    private Button button(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        b.setTextColor(primary ? 0xFF160C04 : TEXT);
        b.setPadding((int) dp(20), (int) dp(10), (int) dp(20), (int) dp(10));
        b.setMinHeight(0);
        b.setMinimumHeight((int) dp(46));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        int fillNormal = primary ? ACCENT : CARD;
        int fillPressed = primary ? 0xFFFF8A45 : 0xFF1B2A38;
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, round(fillPressed, primary ? 0 : 0x33FFFFFF, 10));
        sl.addState(new int[]{}, round(fillNormal, primary ? 0 : 0x22FFFFFF, 10));
        b.setBackground(sl);
        return b;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private View gap(float h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, (int) dp(h)));
        return v;
    }

    private void setScreen(View v, String tag) {
        uiLayer.removeAllViews();
        v.setTag(tag);
        FrameLayout.LayoutParams lp = match();
        uiLayer.addView(v, lp);
    }

    private LinearLayout panelScreen() {
        LinearLayout l = column();
        l.setPadding((int) dp(24), (int) dp(14), (int) dp(24), (int) dp(14));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF2070C12, 0xE6070C12});
        l.setBackground(g);
        return l;
    }

    private LinearLayout header(String titleText, boolean back) {
        LinearLayout h = row();
        if (back) {
            Button b = button("\u2039", false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) dp(44), (int) dp(42));
            lp.rightMargin = (int) dp(12);
            b.setLayoutParams(lp);
            b.setTextSize(20);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showMenu(); }
            });
            h.addView(b);
        }
        TextView t = label(titleText, 24, TEXT, true);
        t.setLetterSpacing(0.04f);
        h.addView(t);
        h.addView(gap(0));
        return h;
    }

    // ------------------------------------------------------------- screens

    private void showMenu() {
        racing = false;
        resultShown = false;
        handler.removeCallbacks(pump);
        renderer.paused = false;
        hud.setVisibility(View.GONE);
        hud.setPaused(true);
        glView.queueEvent(new Runnable() {
            @Override public void run() {
                renderer.clearRace();
                renderer.showcaseColor = Levels.CARS[Prefs.selectedCar].color;
                renderer.showcaseTrack = 0;
            }
        });

        FrameLayout screen = new FrameLayout(this);
        LinearLayout panel = column();
        panel.setPadding((int) dp(34), (int) dp(26), (int) dp(34), (int) dp(26));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF2070C12, 0xE6070C12, 0x00070C12});
        panel.setBackground(g);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams((int) dp(400),
                ViewGroup.LayoutParams.MATCH_PARENT);
        screen.addView(panel, plp);

        TextView logo = label("APEX", 46, TEXT, true);
        logo.setLetterSpacing(0.12f);
        panel.addView(logo);
        TextView logo2 = label("RACER", 46, ACCENT, true);
        logo2.setLetterSpacing(0.12f);
        panel.addView(logo2);

        TextView sub = label("Twelve levels. Six circuits. Pure speed.", 13, DIM, false);
        sub.setPadding(0, (int) dp(2), 0, (int) dp(18));
        panel.addView(sub);

        LinearLayout coinsRow = row();
        TextView cIcon = label("\u25c6", 15, ACCENT, true);
        coinsRow.addView(cIcon);
        TextView coins = label(String.valueOf(Prefs.coins), 17, TEXT, true);
        coins.setPadding((int) dp(8), 0, 0, 0);
        coinsRow.addView(coins);
        coinsRow.setPadding(0, 0, 0, (int) dp(14));
        panel.addView(coinsRow);

        Button career = button("CAREER  \u00b7  " + Prefs.unlocked + "/" + Levels.CAREER.length, true);
        career.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCareer(); }
        });
        panel.addView(career, rowLp(46, 8));

        Button quick = button("QUICK RACE", false);
        quick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showQuick(); }
        });
        panel.addView(quick, rowLp(46, 8));

        Button garage = button("GARAGE", false);
        garage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showGarage(); }
        });
        panel.addView(garage, rowLp(46, 8));

        Button options = button("SETTINGS", false);
        options.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showOptions(); }
        });
        panel.addView(options, rowLp(46, 8));

        TextView credit = label("Offline arcade racing  \u00b7  v1.0", 11, 0x66A9BCCD, false);
        credit.setPadding(0, (int) dp(16), 0, 0);
        panel.addView(credit);

        setScreen(screen, "menu");
    }

    private LinearLayout.LayoutParams rowLp(float height, float bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(height));
        lp.bottomMargin = (int) dp(bottom);
        return lp;
    }

    private void showCareer() {
        LinearLayout screen = panelScreen();
        screen.setTag("career");
        screen.addView(header("CAREER", true));

        TextView sub = label("Finish inside the target position to unlock the next level.", 12, DIM, false);
        sub.setPadding(0, (int) dp(4), 0, (int) dp(10));
        screen.addView(sub);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = column();
        for (int i = 0; i < Levels.CAREER.length; i++) {
            final int idx = i;
            final Levels.Level lv = Levels.CAREER[i];
            boolean locked = i > Prefs.unlocked;
            boolean done = i < Prefs.unlocked;

            LinearLayout r = row();
            GradientDrawable bg = round(locked ? 0xFF0E1720 : CARD, locked ? 0x11FFFFFF : 0x22FFFFFF, 12);
            r.setBackground(bg);
            r.setPadding((int) dp(16), (int) dp(10), (int) dp(16), (int) dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(62));
            lp.bottomMargin = (int) dp(8);
            r.setLayoutParams(lp);

            TextView num = label(String.format(java.util.Locale.US, "%02d", i + 1), 20, locked ? 0x66FFFFFF : ACCENT, true);
            num.setMinWidth((int) dp(46));
            r.addView(num);

            LinearLayout info = column();
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView name = label(lv.name, 16, locked ? 0xFF66707A : TEXT, true);
            info.addView(name);
            TextView meta = label(Levels.TRACKS[lv.track].name + "  \u00b7  " + lv.laps + " laps  \u00b7  "
                    + (lv.needPlace == 1 ? "WIN" : "TOP " + lv.needPlace), 12, locked ? 0xFF4E5A66 : DIM, false);
            info.addView(meta);
            r.addView(info);

            String status;
            if (locked) status = "LOCKED";
            else if (done) status = "DONE";
            else status = "RACE \u203a";
            TextView st = label(status, 13, locked ? 0xFF4E5A66 : (done ? CYAN : (idx == Prefs.unlocked ? ACCENT : DIM)), true);
            r.addView(st);

            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (idx > Prefs.unlocked) {
                        Toast.makeText(MainActivity.this, "Finish level " + Prefs.unlocked + " first",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    startRace(lv.track, Prefs.selectedCar, lv.laps, lv.rivals, Race.MODE_CAREER, idx);
                }
            });
            list.addView(r);
        }
        sv.addView(list);
        screen.addView(sv);
        setScreen(screen, "career");
    }

    private void showQuick() {
        LinearLayout screen = panelScreen();
        screen.addView(header("QUICK RACE", true));

        LinearLayout toggles = row();
        toggles.setPadding(0, (int) dp(6), 0, (int) dp(10));

        final TextView lapsVal = label("LAPS  " + Prefs.laps, 13, TEXT, true);
        Button lapsBtn = button("\u2212", false);
        lapsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.laps = Prefs.laps <= 1 ? 5 : Prefs.laps - 1;
                lapsVal.setText("LAPS  " + Prefs.laps);
                Prefs.save();
            }
        });
        Button lapsPlus = button("+", false);
        lapsPlus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.laps = Prefs.laps >= 5 ? 1 : Prefs.laps + 1;
                lapsVal.setText("LAPS  " + Prefs.laps);
                Prefs.save();
            }
        });
        toggles.addView(lapsBtn, smallLp());
        toggles.addView(lapsVal);
        toggles.addView(lapsPlus, smallLp());

        toggles.addView(gap(18));

        final TextView rivVal = label("RIVALS  " + Prefs.rivals, 13, TEXT, true);
        Button rivBtn = button("\u2212", false);
        rivBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.rivals = Prefs.rivals <= 1 ? 7 : Prefs.rivals - 1;
                rivVal.setText("RIVALS  " + Prefs.rivals);
                Prefs.save();
            }
        });
        Button rivPlus = button("+", false);
        rivPlus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.rivals = Prefs.rivals >= 7 ? 1 : Prefs.rivals + 1;
                rivVal.setText("RIVALS  " + Prefs.rivals);
                Prefs.save();
            }
        });
        toggles.addView(rivBtn, smallLp());
        toggles.addView(rivVal);
        toggles.addView(rivPlus, smallLp());
        toggles.addView(gap(18));

        Button tt = button("TIME TRIAL", false);
        tt.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startRace(0, Prefs.selectedCar, Prefs.laps, 0, Race.MODE_TIME, -1);
            }
        });
        toggles.addView(tt);
        screen.addView(toggles);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = column();
        for (int i = 0; i < Levels.TRACKS.length; i++) {
            final int idx = i;
            LinearLayout r = row();
            r.setBackground(round(CARD, 0x22FFFFFF, 12));
            r.setPadding((int) dp(16), (int) dp(10), (int) dp(16), (int) dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(58));
            lp.bottomMargin = (int) dp(8);
            r.setLayoutParams(lp);
            TextView name = label(Levels.TRACKS[i].name, 16, TEXT, true);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(name);
            String best = Prefs.bestLap[i] > 0 ? "BEST " + fmt(Prefs.bestLap[i]) : "NO TIME";
            r.addView(label(best, 12, DIM, false));
            r.addView(gap(10));
            r.addView(label("RACE \u203a", 13, ACCENT, true));
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startRace(idx, Prefs.selectedCar, Prefs.laps, Prefs.rivals, Race.MODE_QUICK, -1);
                }
            });
            list.addView(r);
        }
        sv.addView(list);
        screen.addView(sv);
        setScreen(screen, "quick");
    }

    private LinearLayout.LayoutParams smallLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) dp(38), (int) dp(34));
        lp.leftMargin = (int) dp(6);
        lp.rightMargin = (int) dp(6);
        return lp;
    }

    private void showGarage() {
        LinearLayout screen = panelScreen();
        screen.addView(header("GARAGE", true));
        TextView coins = label("\u25c6 " + Prefs.coins + " coins", 13, ACCENT, true);
        coins.setPadding(0, (int) dp(4), 0, (int) dp(10));
        screen.addView(coins);

        HorizontalScrollView sv = new HorizontalScrollView(this);
        LinearLayout list = row();
        list.setPadding(0, 0, 0, (int) dp(8));
        for (int i = 0; i < Levels.CARS.length; i++) {
            final int idx = i;
            final Levels.CarDef car = Levels.CARS[i];
            boolean owned = Prefs.ownsCar(i);
            boolean selected = Prefs.selectedCar == i;

            LinearLayout card = column();
            card.setBackground(round(selected ? 0xFF1A2A38 : CARD,
                    selected ? ACCENT : 0x22FFFFFF, 14));
            card.setPadding((int) dp(16), (int) dp(14), (int) dp(16), (int) dp(14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) dp(224),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) dp(12);
            card.setLayoutParams(lp);

            TextView name = label(car.name, 18, TEXT, true);
            card.addView(name);
            card.addView(label(car.tag, 12, DIM, false));
            card.addView(gap(8));

            stat(card, "SPEED", car.topSpeed / 82f);
            stat(card, "ACCEL", car.accel / 12.6f);
            stat(card, "GRIP", car.grip);
            card.addView(gap(8));

            if (!owned) {
                card.addView(label("\u25c6 " + car.cost, 14, ACCENT, true));
                card.addView(gap(6));
                Button buy = button("BUY", true);
                buy.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (Prefs.coins < car.cost) {
                            Toast.makeText(MainActivity.this, "Not enough coins", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Prefs.coins -= car.cost;
                        Prefs.ownCar(idx);
                        Prefs.selectedCar = idx;
                        Prefs.save();
                        showGarage();
                    }
                });
                card.addView(buy, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(42)));
            } else if (selected) {
                card.addView(label("SELECTED", 14, CYAN, true));
            } else {
                Button sel = button("SELECT", false);
                sel.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.selectedCar = idx;
                        Prefs.save();
                        showGarage();
                    }
                });
                card.addView(sel, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(42)));
            }
            list.addView(card);
        }
        sv.addView(list);
        screen.addView(sv);
        setScreen(screen, "garage");
    }

    private void stat(LinearLayout parent, String name, float frac) {
        LinearLayout r = row();
        TextView n = label(name, 10, DIM, true);
        n.setWidth((int) dp(52));
        r.addView(n);
        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(round(0xFF22303D, 0, 4));
        float f = MathX.clamp(frac, 0.05f, 1f);
        View fill = new View(this);
        fill.setBackground(round(ACCENT, 0, 4));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, (int) dp(7), f);
        bar.addView(fill, flp);
        View rest = new View(this);
        bar.addView(rest, new LinearLayout.LayoutParams(0, (int) dp(7), 1f - f + 0.001f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, (int) dp(7), 1f);
        r.addView(bar, blp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) dp(4);
        r.setLayoutParams(rlp);
        parent.addView(r);
    }

    private void showOptions() {
        LinearLayout screen = panelScreen();
        screen.addView(header("SETTINGS", true));

        screen.addView(sectionLabel("CONTROLS"));
        LinearLayout modes = row();
        modes.setPadding(0, (int) dp(8), 0, (int) dp(14));
        Button touch = button("TOUCH BUTTONS", Prefs.controls != 1);
        touch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.controls = 0;
                Prefs.save();
                renderer.input.controlMode = 0;
                showOptions();
            }
        });
        Button tilt = button("TILT STEERING", Prefs.controls == 1);
        tilt.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.controls = 1;
                Prefs.save();
                renderer.input.controlMode = 1;
                showOptions();
            }
        });
        modes.addView(touch);
        modes.addView(gap(0));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, (int) dp(42));
        tlp.rightMargin = (int) dp(10);
        tilt.setLayoutParams(tlp);
        modes.addView(tilt);
        screen.addView(modes);

        screen.addView(sectionLabel("BEST LAPS"));
        LinearLayout best = column();
        best.setPadding(0, (int) dp(6), 0, (int) dp(12));
        for (int i = 0; i < Levels.TRACKS.length; i++) {
            LinearLayout r = row();
            TextView n = label(Levels.TRACKS[i].name, 13, TEXT, false);
            n.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(n);
            r.addView(label(Prefs.bestLap[i] > 0 ? fmt(Prefs.bestLap[i]) : "\u2014", 13, ACCENT, true));
            best.addView(r);
        }
        screen.addView(best);

        Button reset = button("RESET PROGRESS", false);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Reset progress?")
                        .setMessage("Coins, unlocked levels, cars and best laps will be deleted.")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("RESET", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int w) {
                                Prefs.coins = 1200;
                                Prefs.unlocked = 0;
                                Prefs.carsMask = 1;
                                Prefs.selectedCar = 0;
                                for (int i = 0; i < Prefs.bestLap.length; i++) Prefs.bestLap[i] = 0;
                                Prefs.save();
                                Toast.makeText(MainActivity.this, "Progress reset", Toast.LENGTH_SHORT).show();
                                showMenu();
                            }
                        }).show();
            }
        });
        screen.addView(reset, rowLp(44, 8));

        TextView credit = label("Built with a custom OpenGL ES 3.0 engine. No ads. No network.", 11, DIM, false);
        credit.setPadding(0, (int) dp(10), 0, 0);
        screen.addView(credit);

        setScreen(screen, "options");
    }

    // ------------------------------------------------------------- racing

    private void startRace(int track, int car, int laps, int rivals, int mode, int level) {
        raceTrack = MathX.clamp(track, 0, Levels.TRACKS.length - 1);
        raceCar = MathX.clamp(car, 0, Levels.CARS.length - 1);
        raceLaps = Math.max(1, laps);
        raceRivals = MathX.clamp(rivals, 0, 7);
        raceMode = mode;
        raceLevel = level;

        racing = true;
        resultShown = false;
        uiLayer.removeAllViews();
        hud.setVisibility(View.VISIBLE);
        hud.setPaused(false);
        renderer.paused = false;
        renderer.input.controlMode = Prefs.controls;

        if (Prefs.controls == 1 && sensors != null && accelerometer != null && !sensorRegistered) {
            sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            sensorRegistered = true;
        }

        glView.queueEvent(new Runnable() {
            @Override public void run() {
                Track t = renderer.trackFor(raceTrack);
                renderer.artFor(raceTrack);
                Levels.CarDef def = Levels.CARS[raceCar];
                Race r = new Race(t, def, raceLaps, raceRivals, raceMode, raceLevel, Levels.RIVAL_COLORS);
                renderer.setRace(r);
            }
        });
        handler.removeCallbacks(pump);
        handler.postDelayed(pump, 900);
    }

    @Override
    public void onPausePressed() {
        if (!racing || resultShown) return;
        renderer.paused = true;
        hud.setPaused(true);
        LinearLayout screen = panelScreen();
        screen.setGravity(Gravity.CENTER);
        screen.setBackgroundColor(0xD9060B10);
        screen.setPadding((int) dp(40), (int) dp(20), (int) dp(40), (int) dp(20));

        TextView t = label("PAUSED", 34, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, (int) dp(16));
        screen.addView(t);

        Button resume = button("RESUME", true);
        resume.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { resumeRace(); }
        });
        screen.addView(resume, rowLp(48, 10));

        Button restart = button("RESTART", false);
        restart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startRace(raceTrack, raceCar, raceLaps, raceRivals, raceMode, raceLevel);
            }
        });
        screen.addView(restart, rowLp(46, 10));

        Button quit = button("QUIT TO MENU", false);
        quit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { quitToMenu(); }
        });
        screen.addView(quit, rowLp(46, 10));

        setScreen(screen, "pause");
    }

    private void resumeRace() {
        uiLayer.removeAllViews();
        renderer.paused = false;
        hud.setPaused(false);
        handler.removeCallbacks(pump);
        handler.postDelayed(pump, 180);
    }

    private void quitToMenu() {
        racing = false;
        resultShown = false;
        handler.removeCallbacks(pump);
        glView.queueEvent(new Runnable() {
            @Override public void run() { renderer.clearRace(); }
        });
        hud.setVisibility(View.GONE);
        if (sensorRegistered) {
            sensors.unregisterListener(this);
            sensorRegistered = false;
        }
        renderer.input.release();
        showMenu();
    }

    private void showResults() {
        Race r = renderer.race;
        if (r == null) { quitToMenu(); return; }
        renderer.paused = true;
        hud.setPaused(true);
        hud.setVisibility(View.GONE);

        int place = r.place;
        int total = r.total;
        float time = r.time;
        float best = r.bestLap;
        int base = raceMode == Race.MODE_CAREER
                ? Levels.CAREER[MathX.clamp(raceLevel, 0, Levels.CAREER.length - 1)].reward
                : (raceMode == Race.MODE_TIME ? 260 : 340);
        int earned = r.coins(base);
        boolean won;
        if (raceMode == Race.MODE_CAREER) {
            Levels.Level lv = Levels.CAREER[MathX.clamp(raceLevel, 0, Levels.CAREER.length - 1)];
            won = place <= lv.needPlace;
        } else {
            won = place <= 1 && total > 1;
        }

        Prefs.coins += earned;
        if (best > 0) Prefs.setBest(raceTrack, best);
        boolean justUnlocked = false;
        if (raceMode == Race.MODE_CAREER && won && raceLevel == Prefs.unlocked
                && Prefs.unlocked < Levels.CAREER.length) {
            Prefs.unlocked++;
            justUnlocked = true;
        }
        Prefs.save();

        LinearLayout screen = panelScreen();
        screen.setBackgroundColor(0xE6060B10);
        screen.setGravity(Gravity.CENTER);

        String headline;
        if (raceMode == Race.MODE_TIME) headline = "TIME TRIAL COMPLETE";
        else if (won) headline = "RACE WON";
        else headline = "FINISHED";
        TextView t = label(headline, 13, won ? CYAN : ACCENT, true);
        t.setLetterSpacing(0.18f);
        t.setGravity(Gravity.CENTER);
        screen.addView(t);

        TextView pos = label(place + getSuffix(place) + "  /  " + total, 40, TEXT, true);
        pos.setGravity(Gravity.CENTER);
        screen.addView(pos);

        LinearLayout stats = row();
        stats.setGravity(Gravity.CENTER);
        stats.addView(statBox("TIME", fmt(time)));
        stats.addView(statBox("BEST LAP", best > 0 ? fmt(best) : "\u2014"));
        stats.addView(statBox("COINS", "+" + earned));
        screen.addView(stats);

        if (justUnlocked) {
            TextView u = label("NEW LEVEL UNLOCKED", 12, CYAN, true);
            u.setGravity(Gravity.CENTER);
            screen.addView(u);
        }

        LinearLayout buttons = row();
        buttons.setGravity(Gravity.CENTER);
        buttons.setPadding(0, (int) dp(14), 0, 0);

        Button retry = button("RETRY", false);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startRace(raceTrack, raceCar, raceLaps, raceRivals, raceMode, raceLevel);
            }
        });
        buttons.addView(retry);

        if (raceMode == Race.MODE_CAREER && won && raceLevel + 1 < Levels.CAREER.length) {
            Button next = button("NEXT LEVEL", true);
            next.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Levels.Level n = Levels.CAREER[raceLevel + 1];
                    startRace(n.track, Prefs.selectedCar, n.laps, n.rivals, Race.MODE_CAREER, raceLevel + 1);
                }
            });
            buttons.addView(next);
        }

        Button menu = button("MENU", false);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { quitToMenu(); }
        });
        buttons.addView(menu);
        screen.addView(buttons);

        setScreen(screen, "results");
        racing = false;
        handler.removeCallbacks(pump);
        if (sensorRegistered) {
            sensors.unregisterListener(this);
            sensorRegistered = false;
        }
    }

    private LinearLayout statBox(String name, String value) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        box.setPadding((int) dp(18), (int) dp(6), (int) dp(18), (int) dp(6));
        TextView v = label(value, 20, TEXT, true);
        v.setGravity(Gravity.CENTER);
        box.addView(v);
        TextView n = label(name, 10, DIM, true);
        n.setLetterSpacing(0.14f);
        n.setGravity(Gravity.CENTER);
        box.addView(n);
        return box;
    }

    private String getSuffix(int place) {
        if (place <= 0) return "";
        if (place % 100 >= 11 && place % 100 <= 13) return "TH";
        switch (place % 10) {
            case 1: return "ST";
            case 2: return "ND";
            case 3: return "RD";
            default: return "TH";
        }
    }

    private String fmt(float sec) {
        if (sec <= 0) return "\u2014";
        int m = (int) (sec / 60);
        float s = sec - m * 60;
        return String.format(java.util.Locale.US, "%d:%05.2f", m, s);
    }

    // ------------------------------------------------------------- EGL

    private EGLConfig pick(EGL10 egl, EGLDisplay display, int[] attrib) {
        EGLConfig[] configs = new EGLConfig[1];
        int[] num = new int[1];
        try {
            if (egl.eglChooseConfig(display, attrib, configs, 1, num) && num[0] > 0) {
                return configs[0];
            }
        } catch (Exception ignored) { }
        return null;
    }

    private GLSurfaceView.EGLConfigChooser makeChooser() {
        return new GLSurfaceView.EGLConfigChooser() {
            @Override
            public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
                int[] msaa = {
                        0x3040, 0x0040,
                        EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8,
                        EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
                        EGL10.EGL_DEPTH_SIZE, 16,
                        0x3032, 1, 0x3031, 4,
                        EGL10.EGL_NONE};
                EGLConfig c = pick(egl, display, msaa);
                if (c != null) return c;
                int[] plain = {
                        0x3040, 0x0040,
                        EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8,
                        EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
                        EGL10.EGL_DEPTH_SIZE, 16,
                        EGL10.EGL_NONE};
                c = pick(egl, display, plain);
                if (c != null) return c;
                int[] fallback = {
                        EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8,
                        EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
                        EGL10.EGL_DEPTH_SIZE, 16,
                        EGL10.EGL_NONE};
                return pick(egl, display, fallback);
            }
        };
    }
}
