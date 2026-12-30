package passplease.advancedRocketry.api;
public class ARConfiguration { public java.util.List<Class<?>> bypassEntity=java.util.List.of(); public boolean enableOxygen=true, scrubberRequiresCartrige, enableNausea; public double oxygenVentPowerMultiplier=1, oxygenVentConsumptionMult=1; public int oxygenVentSize=32; public static ARConfiguration getCurrentConfig(){return new ARConfiguration();}}
