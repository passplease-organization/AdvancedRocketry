package passplease.advancedRocketry.api;
public class ARConfiguration {
public int solarGeneratorMult=1;
public static final ARConfiguration CONFIG=new ARConfiguration();
public static ARConfiguration getCurrentConfig(){return CONFIG;}
}
