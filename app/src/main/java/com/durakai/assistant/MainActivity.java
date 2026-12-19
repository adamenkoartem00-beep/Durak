package com.durakai.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 42;
    private MediaProjectionManager projectionManager;
    private Spinner deckSpinner, trumpSpinner, phaseSpinner, opponentSpinner;
    private Spinner attackOneSpinner, defenseOneSpinner, attackTwoSpinner, defenseTwoSpinner;
    private GridLayout handGrid;
    private TextView resultText;
    private final List<CheckBox> handChecks = new ArrayList<>();
    private List<DurakAdvisor.Card> currentDeck = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        projectionManager = (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 32);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("DURAK AI");
        title.setTextSize(26);
        title.setPadding(0, 0, 0, 8);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText("Помощник по подкидному дураку. Пока состояние партии вводится вручную: автоматическое распознавание карт с экрана ещё не подключено.");
        intro.setTextSize(15);
        intro.setPadding(0, 0, 0, 18);
        root.addView(intro);

        addLabel(root, "Колода");
        deckSpinner = addSpinner(root, new String[]{"36 карт", "24 карты"});
        addLabel(root, "Козырная масть");
        trumpSpinner = addSpinner(root, new String[]{"♠ Пики", "♥ Червы", "♦ Бубны", "♣ Трефы"});
        addLabel(root, "Текущая ситуация");
        phaseSpinner = addSpinner(root, new String[]{"Атакую", "Отбиваюсь", "Подкидываю"});
        addLabel(root, "Мои карты — отметь все карты на руке");
        handGrid = new GridLayout(this);
        handGrid.setColumnCount(4);
        root.addView(handGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addLabel(root, "Карты на столе — первая пара");
        addLabel(root, "Атакующая карта");
        attackOneSpinner = addCardSpinner(root);
        addLabel(root, "Карта отбоя (оставь «нет карты», если ещё не отбились)");
        defenseOneSpinner = addCardSpinner(root);
        addLabel(root, "Дополнительная пара на столе (если есть)");
        addLabel(root, "Вторая атакующая карта");
        attackTwoSpinner = addCardSpinner(root);
        addLabel(root, "Вторая карта отбоя");
        defenseTwoSpinner = addCardSpinner(root);

        addLabel(root, "Сколько карт у главного соперника?");
        opponentSpinner = addSpinner(root, new String[]{"0", "1", "2", "3", "4", "5", "6"});
        
        Button advise = new Button(this);
        advise.setText("ПОДСКАЗАТЬ ЛУЧШИЙ ХОД");
        root.addView(advise);
        resultText = new TextView(this);
        resultText.setText("Выбери карты и нажми «Подсказать лучший ход».");
        resultText.setTextSize(18);
        resultText.setPadding(4, 18, 4, 18);
        root.addView(resultText);

        TextView captureTitle = new TextView(this);
        captureTitle.setText("Захват экрана");
        captureTitle.setTextSize(19);
        captureTitle.setPadding(0, 18, 0, 4);
        root.addView(captureTitle);
        Button start = new Button(this);
        start.setText("Разрешить захват экрана");
        root.addView(start);
        Button stop = new Button(this);
        stop.setText("Остановить помощник");
        root.addView(stop);

        setContentView(scroll);
        rebuildHandCards();
        deckSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                rebuildHandCards();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        advise.setOnClickListener(v -> calculateAdvice());
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent overlay = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(overlay);
                return;
            }
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_CAPTURE);
        });
        stop.setOnClickListener(v -> stopService(new Intent(this, CaptureService.class)));
    }

    private void addLabel(LinearLayout root, String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(16);
        label.setPadding(0, 14, 0, 5);
        root.addView(label);
    }

    private Spinner addSpinner(LinearLayout root, String[] values) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        root.addView(spinner);
        return spinner;
    }

    private Spinner addCardSpinner(LinearLayout root) {
        Spinner spinner = new Spinner(this);
        root.addView(spinner);
        return spinner;
    }

    private void rebuildHandCards() {
        int size = deckSpinner.getSelectedItemPosition() == 1 ? 24 : 36;
        currentDeck = DurakAdvisor.allCards(size);
        handGrid.removeAllViews();
        handChecks.clear();
        for (DurakAdvisor.Card card : currentDeck) {
            CheckBox check = new CheckBox(this);
            check.setText(card.toString());
            check.setTextSize(15);
            check.setPadding(2, 2, 2, 2);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            handGrid.addView(check, lp);
            handChecks.add(check);
        }
        List<String> options = new ArrayList<>();
        options.add("— нет карты —");
        for (DurakAdvisor.Card card : currentDeck) options.add(card.toString());
        setCardOptions(attackOneSpinner, options);
        setCardOptions(defenseOneSpinner, options);
        setCardOptions(attackTwoSpinner, options);
        setCardOptions(defenseTwoSpinner, options);
    }

    private void setCardOptions(Spinner spinner, List<String> options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private DurakAdvisor.Card selectedTableCard(Spinner spinner) {
        int index = spinner.getSelectedItemPosition();
        if (index <= 0 || index - 1 >= currentDeck.size()) return null;
        return currentDeck.get(index - 1);
    }

    private void calculateAdvice() {
        try {
            List<DurakAdvisor.Card> hand = new ArrayList<>();
            for (int i = 0; i < handChecks.size(); i++) {
                if (handChecks.get(i).isChecked()) hand.add(currentDeck.get(i));
            }
            DurakAdvisor.Suit trump = DurakAdvisor.Suit.values()[trumpSpinner.getSelectedItemPosition()];
            DurakAdvisor.Phase phase = DurakAdvisor.Phase.values()[phaseSpinner.getSelectedItemPosition()];
            List<DurakAdvisor.TablePair> table = new ArrayList<>();
            List<DurakAdvisor.Card> seen = new ArrayList<>();
            addPair(table, seen, attackOneSpinner, defenseOneSpinner, trump);
            addPair(table, seen, attackTwoSpinner, defenseTwoSpinner, trump);
            if (phase != DurakAdvisor.Phase.ATTACK && table.isEmpty()) {
                resultText.setText("Для отбоя или подкидывания укажи хотя бы одну карту на столе.");
                return;
            }
            Set<DurakAdvisor.Card> known = new HashSet<>();
            for (DurakAdvisor.Card card : hand) {
                if (!known.add(card)) {
                    resultText.setText("Одна и та же карта указана несколько раз.");
                    return;
                }
            }
            for (DurakAdvisor.Card card : seen) {
                if (!known.add(card)) {
                    resultText.setText("Карта на столе не может одновременно находиться у тебя в руке или повторяться.");
                    return;
                }
            }

            DurakAdvisor.Recommendation recommendation =
                    DurakAdvisor.recommend(hand, table, trump, phase);
            StringBuilder output = new StringBuilder(recommendation.toDisplayString());
            if (recommendation.card != null && phase == DurakAdvisor.Phase.ATTACK) {
                int opponentCards = opponentSpinner.getSelectedItemPosition();
                double probability = DurakAdvisor.estimateOpponentBeatProbability(
                        recommendation.card, hand, seen, trump, opponentCards,
                        currentDeck.size());
                if (probability >= 0) {
                    output.append("\n\nОценка шанса, что соперник сможет побить эту карту: ")
                            .append(Math.round(probability * 100)).append("%.");
                    output.append("\nЭто математическая оценка по неизвестным картам, а не гарантия.");
                }
            }
            resultText.setText(output.toString());
            getSharedPreferences("durakai", MODE_PRIVATE).edit()
                    .putString("last_advice", output.toString()).apply();
        } catch (Exception e) {
            resultText.setText("Не удалось рассчитать ход. Проверь выбранные карты и попробуй ещё раз.");
        }
    }

    private void addPair(List<DurakAdvisor.TablePair> table, List<DurakAdvisor.Card> seen,
                         Spinner attackSpinner, Spinner defenseSpinner, DurakAdvisor.Suit trump) {
        DurakAdvisor.Card attack = selectedTableCard(attackSpinner);
        DurakAdvisor.Card defense = selectedTableCard(defenseSpinner);
        if (attack != null) {
            if (defense != null && !defense.beats(attack, trump))
                throw new IllegalArgumentException("Invalid defense card");
            table.add(new DurakAdvisor.TablePair(attack, defense));
            seen.add(attack);
            if (defense != null) seen.add(defense);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK && data != null) {
            Intent service = new Intent(this, CaptureService.class);
            service.putExtra("resultCode", resultCode);
            service.putExtra("data", data);
            startForegroundService(service);
        }
    }
}
