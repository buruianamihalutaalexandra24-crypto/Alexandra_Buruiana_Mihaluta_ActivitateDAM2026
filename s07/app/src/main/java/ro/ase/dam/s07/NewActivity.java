package ro.ase.dam.s07;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import android.widget.ArrayAdapter;

public class NewActivity extends AppCompatActivity {

    private static final String API_KEY = "cheie";

    private EditText etOras;
    private Spinner spinnerZile;
    private TextView tvRezultat;

    private final Executor executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_new);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etOras = findViewById(R.id.mihaluta_alexandra_editare);
        spinnerZile = findViewById(R.id.mihaluta_alexandra_spinner);
        tvRezultat = findViewById(R.id.mihaluta_alexandra_rezultat);

        ArrayAdapter<CharSequence> adapterZile = ArrayAdapter.createFromResource(
                this, R.array.zile, android.R.layout.simple_spinner_item);
        adapterZile.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerZile.setAdapter(adapterZile);
    }

    public void cautaVremea(View view) {
        String oras = etOras.getText().toString().trim();
        if (oras.isEmpty()) {
            Toast.makeText(this, R.string.introdu_oras, Toast.LENGTH_SHORT).show();
            return;
        }

        boolean este5Zile = spinnerZile.getSelectedItemPosition() == 1;

        executor.execute(() -> {
            try {
                String linkOras = "https://dataservice.accuweather.com/locations/v1/cities/search?apikey="
                        + API_KEY + "&q=" + URLEncoder.encode(oras, "UTF-8");
                JSONArray vectorOrase = new JSONArray(citesteUrl(linkOras));

                if (vectorOrase.length() == 0) {
                    handler.post(() -> tvRezultat.setText(R.string.oras_negasit));
                    return;
                }

                JSONObject primulOras = vectorOrase.getJSONObject(0);
                String cheieOras = primulOras.getString("Key");

                String tipPrognoza = este5Zile ? "5day" : "1day";
                String linkVreme = "https://dataservice.accuweather.com/forecasts/v1/daily/"
                        + tipPrognoza + "/" + cheieOras + "?apikey=" + API_KEY + "&metric=true";
                JSONObject obiectVreme = new JSONObject(citesteUrl(linkVreme));
                JSONArray dailyForecasts = obiectVreme.getJSONArray("DailyForecasts");

                StringBuilder rezultatFinal = new StringBuilder();
                rezultatFinal.append(getString(R.string.cheie_oras, cheieOras)).append("\n\n");

                for (int i = 0; i < dailyForecasts.length(); i++) {
                    JSONObject zi = dailyForecasts.getJSONObject(i);
                    String data = zi.getString("Date").substring(0, 10);

                    JSONObject temp = zi.getJSONObject("Temperature");
                    double min = temp.getJSONObject("Minimum").getDouble("Value");
                    double max = temp.getJSONObject("Maximum").getDouble("Value");

                    rezultatFinal.append(getString(R.string.linie_zi, data,
                            String.valueOf(min), String.valueOf(max))).append("\n");
                }

                String text = rezultatFinal.toString();
                handler.post(() -> tvRezultat.setText(text));

            } catch (Exception e) {
                String mesaj = getString(R.string.eroare_generica, e.getMessage());
                handler.post(() -> tvRezultat.setText(mesaj));
            }
        });
    }

    private String citesteUrl(String link) throws Exception {
        String raspuns = cerere(link, false);
        if (raspuns == null) {
            raspuns = cerere(link, true);
        }
        if (raspuns == null) {
            throw new IOException("Cheia API nu a fost acceptata");
        }
        return raspuns;
    }

    private String cerere(String link, boolean cuAntet) throws Exception {
        URL url = new URL(link);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        if (cuAntet) {
            conn.setRequestProperty("Authorization", "Bearer " + API_KEY);
        }

        int cod = conn.getResponseCode();
        if (cod == 401 || cod == 403) {
            conn.disconnect();
            return null;
        }
        if (cod != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IOException("Cod raspuns: " + cod);
        }

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder builder = new StringBuilder();
        String linie;
        while ((linie = reader.readLine()) != null) {
            builder.append(linie);
        }
        reader.close();
        conn.disconnect();
        return builder.toString();
    }
}