package com.raftime.endlessocean.skill;

/** One layer of what a skill looks like: a shape, a colour, when it begins (at) and how long it stays (t), and what the shape needs. */
public interface Look {
    boolean has(String k);
    float num(String k, float or);
    String word(String k);
}
