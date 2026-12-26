package dev.aushaif.bls;

public final class UpdateVersion {
    private UpdateVersion() {}

    public static boolean older(String installed, String offered) {
        if (!offered.matches("[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}(-build\\.[0-9]{1,8})?")) return false;
        String[] local = installed.replace("-build", "").split("\\.");
        String[] remote = offered.replace("-build", "").split("\\.");
        for (int i = 0; i < 3; i++) {
            int diff = Integer.parseInt(local[i]) - Integer.parseInt(remote[i]);
            if (diff != 0) return diff < 0;
        }
        int localBuild = local.length == 4 ? Integer.parseInt(local[3]) : 1;
        int remoteBuild = remote.length == 4 ? Integer.parseInt(remote[3]) : 1;
        return localBuild < remoteBuild;
    }
}
