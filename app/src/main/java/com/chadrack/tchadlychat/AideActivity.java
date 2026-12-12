package com.chadrack.tchadlychat;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
public class AideActivity extends Activity{
private LinearLayout historique;
private ScrollView sv;
private EditText etQuestion;
private Button btnEnvoyer;
private final Handler h=new Handler(Looper.getMainLooper());
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
Theme.appliquerFond(this);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(dp(16),dp(16),dp(16),dp(16));
TextView titre=new TextView(this);
titre.setText("Aide TchadlyChat");
titre.setTextColor(Color.WHITE);
titre.setTextSize(22);
titre.setTypeface(null,Typeface.BOLD);
root.addView(titre);
TextView info=new TextView(this);
info.setText("Pose une question sur l'application. L'assistant répond sur TchadlyChat uniquement, et ne lit pas tes messages privés.");
info.setTextColor(Color.rgb(150,165,185));
info.setTextSize(13);
info.setPadding(0,dp(6),0,dp(12));
root.addView(info);
sv=new ScrollView(this);
historique=new LinearLayout(this);
historique.setOrientation(LinearLayout.VERTICAL);
sv.addView(historique);
root.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
LinearLayout bas=new LinearLayout(this);
bas.setOrientation(LinearLayout.HORIZONTAL);
bas.setGravity(Gravity.CENTER_VERTICAL);
etQuestion=new EditText(this);
etQuestion.setHint("Ta question…");
etQuestion.setHintTextColor(Color.rgb(120,135,160));
etQuestion.setTextColor(Color.WHITE);
etQuestion.setMaxLines(3);
bas.addView(etQuestion,new LinearLayout.LayoutParams(0,-2,1f));
btnEnvoyer=new Button(this);
btnEnvoyer.setText("Envoyer");
btnEnvoyer.setAllCaps(false);
btnEnvoyer.setTextColor(Color.WHITE);
btnEnvoyer.setBackgroundColor(Color.rgb(46,120,220));
btnEnvoyer.setOnClickListener(v->envoyer());
bas.addView(btnEnvoyer,new LinearLayout.LayoutParams(dp(110),dp(48)));
root.addView(bas);
setContentView(root);
ajouterBulle("Bonjour ! Pose-moi une question sur TchadlyChat.",false);
}
private void envoyer(){
final String q=etQuestion.getText().toString().trim();
if(q.isEmpty())return;
etQuestion.setText("");
ajouterBulle(q,true);
btnEnvoyer.setEnabled(false);
AiAide.demander(q,new AiAide.Retour(){
@Override public void ok(final String r){h.post(()->{ajouterBulle(r,false);btnEnvoyer.setEnabled(true);});}
@Override public void erreur(final String m){h.post(()->{ajouterBulle(m,false);btnEnvoyer.setEnabled(true);});}
});
}
private void ajouterBulle(String t,boolean moi){
TextView v=new TextView(this);
v.setText(t);
v.setTextColor(Color.WHITE);
v.setTextSize(15);
v.setPadding(dp(12),dp(8),dp(12),dp(8));
v.setBackgroundColor(moi?Color.rgb(100,40,230):Color.rgb(40,44,56));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
p.gravity=moi?Gravity.END:Gravity.START;
p.setMargins(0,dp(6),0,dp(6));
historique.addView(v,p);
sv.post(()->sv.fullScroll(ScrollView.FOCUS_DOWN));
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
