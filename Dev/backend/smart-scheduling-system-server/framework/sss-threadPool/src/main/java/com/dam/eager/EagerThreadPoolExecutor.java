/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.dam.eager;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 快速消费线程池
 */
public class EagerThreadPoolExecutor extends ThreadPoolExecutor {

    /**
     * 正在处理的任务数量
     */
    private final AtomicInteger submittedTaskCount = new AtomicInteger(0);

    public  EagerThreadPoolExecutor(int corePoolSize,
                                   int maximumPoolSize,
                                   long keepAliveTime,
                                   TimeUnit unit,
                                   EagerTaskQueue<Runnable> workQueue,
                                   ThreadFactory threadFactory,
                                   RejectedExecutionHandler handler) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory, handler);
    }

    public static EagerThreadPoolExecutor createEagerThreadPoolExecutor(int corePoolSize,
                                                                 int maximumPoolSize,
                                                                 long keepAliveTime,
                                                                 TimeUnit unit,
                                                                 int queueCapacity,
                                                                 ThreadFactory threadFactory,
                                                                 RejectedExecutionHandler handler) {
        EagerTaskQueue eagerTaskQueue = new EagerTaskQueue(queueCapacity);
        EagerThreadPoolExecutor eagerThreadPoolExecutor = new EagerThreadPoolExecutor(corePoolSize, maximumPoolSize, keepAliveTime, unit, eagerTaskQueue, threadFactory, handler);
        eagerTaskQueue.setExecutor(eagerThreadPoolExecutor);
        return eagerThreadPoolExecutor;
    }

    public int getSubmittedTaskCount() {
        return submittedTaskCount.get();
    }

    @Override
    protected void afterExecute(Runnable r, Throwable t) {
        // 任务执行完成，将正在执行数量-1
        submittedTaskCount.decrementAndGet();
    }

    @Override
    public void execute(Runnable command) {
//        System.out.println("使用快速消费线程池执行任务");

        // 将正在执行任务数量 + 1
        submittedTaskCount.incrementAndGet();
        try {
            super.execute(command);
        } catch (RejectedExecutionException ex) {
            // 任务被拒绝，间隔一定时间，将任务重新投递到队列
            EagerTaskQueue eagerTaskQueue = (EagerTaskQueue) super.getQueue();
            try {
                if (!eagerTaskQueue.retryOffer(command, 0, TimeUnit.MILLISECONDS)) {
                    // 队列已满，使用拒绝策略
                    submittedTaskCount.decrementAndGet();
                    throw new RejectedExecutionException("Queue capacity is full.", ex);
                }
            } catch (InterruptedException iex) {
                // 重试失败，将正在执行任务数量 - 1
                submittedTaskCount.decrementAndGet();
                throw new RejectedExecutionException(iex);
            }
        } catch (Exception ex) {
            // 执行失败，将正在执行任务数量 - 1
            submittedTaskCount.decrementAndGet();
            throw ex;
        }
    }
}
