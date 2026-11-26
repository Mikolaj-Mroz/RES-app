package com.codibly.evcharging.charger;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChargerService {

    private final ChargerRepository chargerRepository;

    public ChargerService(ChargerRepository chargerRepository) {
        this.chargerRepository = chargerRepository;
    }

    @Transactional(readOnly = true)
    public List<ChargerResponse> listChargers() {
        return chargerRepository.findAllByOrderByCodeAsc().stream()
                .map(ChargerResponse::from)
                .toList();
    }
}
