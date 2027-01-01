pub struct FuelCalculator;

impl FuelCalculator {
    pub fn calculate_l_100km(maf: f64, speed: f64) -> f64 {
        if speed < 1.0 { return 0.0; }
        let density = 0.832; // Diesel density kg/L
        let afr = 18.5; // Diesel lean AFR
        let mass_g_s = maf / afr;
        let l_s = mass_g_s / (density * 1000.0);
        ((l_s * 3600.0 * 100.0) / speed).max(0.0)
    }

    pub fn estimate_cost(liters: f64, price_per_l: f64) -> f64 {
        liters * price_per_l
    }
}
