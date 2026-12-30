# Keep GlanceAppWidget, Receiver, and zero-arg constructors
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(...); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(...); }

# Keep ActionCallback implementations (fixes a known AGP 9.0 / R8 full-mode bug)
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
-keep class * extends androidx.glance.appwidget.action.ActionCallback { public <init>(); }

# WorkManager loads InputMerger classes by name and requires their no-arg constructors.
-keep class * extends androidx.work.InputMerger { public <init>(); }
