package com.zsim.core.components;

import com.zsim.core.combat.WeaponType;

import java.util.Objects;

public final class EquipmentComponent implements Component {

    private WeaponType weapon = WeaponType.UNARMED;

    public WeaponType getWeapon() {
        return weapon;
    }

    public void equip(WeaponType weapon) {

        this.weapon = Objects.requireNonNull(weapon);
    }
}
