@ ROM uji buatan sendiri: HP (32-bit di 0x02000000) mulai 100 dan berkurang 1 tiap A ditekan.
    .arm
    .text
_start:
    b main
    .space 0xB2 - 4
    .byte 0x96          @ penanda header GBA
    .space 0xC0 - 0xB3
main:
    mov r0, #0x04000000
    ldr r1, =0x0403     @ mode 3, BG2 aktif
    strh r1, [r0]
    mov r2, #0x06000000
    mov r1, #0x1F       @ piksel pertama merah
    strh r1, [r2]
    mov r4, #0x02000000
    mov r5, #100
    str r5, [r4]
    ldr r6, =0x04000130 @ KEYINPUT, bit 0 = A, 0 berarti ditekan
    mov r7, #1
loop:
    ldrh r1, [r6]
    and r1, r1, #1
    cmp r1, #0
    bne store
    cmp r7, #1
    bne store
    ldr r5, [r4]
    sub r5, r5, #1
    str r5, [r4]
store:
    mov r7, r1
    b loop
    .ltorg
