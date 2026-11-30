package com.zjude.integrated.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WechatPayClientTest
{
    @Test
    void buildsMerchantOrderNumberInPathAndMerchantIdInQuery()
    {
        assertEquals("/v3/pay/transactions/out-trade-no/20261129320411?mchid=1230000109",
                WechatPayClient.queryPathByOutTradeNo("20261129320411", "1230000109"));
    }

    @Test
    void encodesReservedCharactersInMerchantOrderNumberPathSegment()
    {
        assertEquals("/v3/pay/transactions/out-trade-no/ORDER%2F123?mchid=1230000109",
                WechatPayClient.queryPathByOutTradeNo("ORDER/123", "1230000109"));
    }
}
