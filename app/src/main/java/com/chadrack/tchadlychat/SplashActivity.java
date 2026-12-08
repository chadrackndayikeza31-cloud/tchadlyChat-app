package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
public class SplashActivity extends Activity{
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setGravity(Gravity.CENTER);
root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(30,144,255),Color.rgb(138,43,226)}));
TextView logo=new TextView(this);
logo.setText("");logo.setBackground(getResources().getDrawable(R.drawable.logo_tchadlychat));logo.setLayoutParams(new LinearLayout.LayoutParams(dp(120),dp(120)));
logo.setTextSize(64);
logo.setGravity(Gravity.CENTER);
root.addView(logo);
TextView nom=new TextView(this);
nom.setText("TchadlyChat");
nom.setTextColor(Color.WHITE);
nom.setTextSize(26);
nom.setTypeface(null,Typeface.BOLD);
nom.setGravity(Gravity.CENTER);
nom.setPadding(0,dp(12),0,0);
root.addView(nom);
root.setAlpha(0f);
setContentView(root);
root.animate().alpha(1f).setDuration(900).start();
new Handler(Looper.getMainLooper()).postDelayed(()->{
startActivity(new Intent(this,MainActivity.class));
overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out);
finish();
},1800);
}
private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
